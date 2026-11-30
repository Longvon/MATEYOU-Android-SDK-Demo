package com.longvon.android_sdk_demo

import android.util.Base64
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher

/**
 * 云端登录字段加密工具。
 *
 * 依据 LongvonSDKAndroid/longvonsdk/.../RsaUtils.java：
 * - 算法 RSA/ECB/PKCS1Padding，1024 位；
 * - 只使用公钥（X.509 Base64）；私钥只在服务端，客户端不持有；
 * - 输出 Base64。这里使用 NO_WRAP，避免参考实现中的换行符导致服务端解密失败。
 */
object CloudRsa {
    private val PUBLIC_KEY =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQD0HqdfmDi1F/uFe9KnHI9faQaO\n" +
            "Oes48GOO8TlcnGVV9kvmK35647N76sz9rc60qnJghhi3eXHxvvtEnr/sEmrXzItGRlnbaxT9My7XW+j+d17TMK\n" +
            "XuN5YuSY6OBhMgv0x4PUi8c8uy1hPKICosuWl1RStkl0G7M5NokM95FAC4RQIDAQAB"

    /** 内置渠道公钥（Base64/SPKI，无换行）；供页面预填与留空兜底。 */
    fun builtInPublicKey(): String = PUBLIC_KEY.replace("\n", "")

    /** 明文 -> 内置公钥加密 -> 无换行 Base64（用户 Token 登录沿用此路径）。 */
    fun encrypt(plain: String): String = encryptWithKey(plain, PUBLIC_KEY)

    /**
     * 用调用方传入的公钥加密（渠道登录用渠道公钥，可能与内置公钥不同）。
     *
     * @param publicKeyBase64 X.509 SPKI 公钥的 Base64，允许带换行/空白；不得是私钥。
     * @throws IllegalArgumentException 公钥非法或明文超过 1024 位 RSA 的 117 字节上限。
     */
    fun encryptWithKey(plain: String, publicKeyBase64: String): String {
        require(plain.isNotEmpty()) { "RSA 加密内容不能为空" }
        val raw = plain.toByteArray(Charsets.UTF_8)
        require(raw.size <= 117) { "RSA 明文超过 117 字节（当前 ${raw.size} 字节）" }
        require(publicKeyBase64.isNotBlank()) { "RSA 公钥不能为空" }
        val keyFactory = KeyFactory.getInstance("RSA")
        val key: PublicKey = try {
            keyFactory.generatePublic(
                X509EncodedKeySpec(Base64.decode(publicKeyBase64, Base64.DEFAULT))
            )
        } catch (e: Exception) {
            throw IllegalArgumentException("RSA 公钥格式非法（需 Base64/X.509 SPKI）：${e.message ?: "未知错误"}")
        }
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return Base64.encodeToString(cipher.doFinal(raw), Base64.NO_WRAP)
    }
}
