// Parse uiautomator XML dump file and print clickable elements with tap centers.
// Usage: node ui-elements.cjs <dump.xml>
const xml = require("fs").readFileSync(process.argv[2], "utf8");
const re = /<node [^>]*>/g;
let m;
const out = [];
while ((m = re.exec(xml))) {
  const tag = m[0];
  if (!/clickable="true"/.test(tag)) continue;
  const text = /text="([^"]*)"/.exec(tag);
  const desc = /content-desc="([^"]*)"/.exec(tag);
  const rid = /resource-id="[^"]*\/([^"]+)"/.exec(tag);
  const b = /bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"/.exec(tag);
  const label = (text && text[1]) || (desc && desc[1]) || (rid && rid[1]) || "(no-label)";
  if (!b) continue;
  const x = Math.round((+b[1] + +b[3]) / 2);
  const y = Math.round((+b[2] + +b[4]) / 2);
  out.push({ label: label.replace(/&#10;/g, "|").replace(/&#38;/g, "&"), rid: rid ? rid[1] : "", x, y });
}
for (const e of out) console.log(`${e.x}\t${e.y}\t${e.rid}\t${e.label}`);
if (out.length === 0) console.log("(no clickable elements)");
