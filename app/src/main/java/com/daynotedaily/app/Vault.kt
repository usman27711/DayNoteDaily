package com.daynotedaily.app

import java.io.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.*

private val rng = SecureRandom()
private fun randomBytes(size:Int) = ByteArray(size).also { rng.nextBytes(it) }
private fun derive(secret: String,salt: ByteArray, rounds: Int): ByteArray {
    val spec=PBEKeySpec(secret.toCharArray(),salt,rounds,256)
    return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
}
fun pinRecord(pin:String):String {
    val salt=randomBytes(16)
    val encoder=java.util.Base64.getEncoder()
    return encoder.encodeToString(salt)+"."+encoder.encodeToString(derive(pin,salt,120000))
}
fun matchesPin(pin:String,stored:String):Boolean {
    val decoder=java.util.Base64.getDecoder()
    return MessageDigest.isEqual(decoder.decode(stored.substringAfter('.')),
        derive(pin,decoder.decode(stored.substringBefore('.')),120000))
}

// Each backup gets a new salt and a unique key. Bound memory for large photo collections.
// Nonces count upwards. An authenticated zero-length final record detects truncation.
object Vault {
    private val magic="DAYNOTE2".toByteArray()
    private const val chunk=262144
    private fun cipher(key:SecretKeySpec,index:Long,end:Boolean,mode:Int):Cipher {
        val nonce=ByteBuffer.allocate(12).putInt(if(end) 1 else 0).putLong(index).array()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode,key,GCMParameterSpec(128,nonce))
            updateAAD(magic)
        }
    }
    fun write(source:InputStream,target:OutputStream,password:String) {
        require(password.length>=8)
        val salt=randomBytes(16)
        val key=SecretKeySpec(derive(password,salt,600000),"AES")
        val out=DataOutputStream(target)
        out.write(magic); out.write(salt)
        val buf=ByteArray(chunk)
        var index=0L
        while(true) {
            val n=source.read(buf).coerceAtLeast(0)
            val enc=cipher(key,index++,n==0,Cipher.ENCRYPT_MODE).doFinal(buf,0,n)
            out.writeInt(n); out.write(enc)
            if(n==0) break
        }
        out.flush()
    }
    fun read(source:InputStream,target:OutputStream,password:String) {
        val input=DataInputStream(source)
        require(ByteArray(magic.size).also {input.readFully(it)}.contentEquals(magic))
        val salt=ByteArray(16).also {input.readFully(it)}
        val key=SecretKeySpec(derive(password,salt,600000),"AES")
        var index=0L
        while(true) {
            val n=input.readInt()
            require(n in 0..chunk)
            val buf=ByteArray(n+16)
            input.readFully(buf)
            val plain=cipher(key,index++,n==0,Cipher.DECRYPT_MODE).doFinal(buf)
            if(n==0) { require(input.read()==-1); break }
            target.write(plain)
        }
        target.flush()
    }
}
