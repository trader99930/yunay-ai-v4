package com.jarvis.assistant.voice;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class ApkV2Signer {
    private static final int APK_SIG_BLOCK_ID_V2 = 1896449818;
    private static final int CHUNK_SIZE = 1048576;
    private static final byte[] MAGIC = "APK Sig Block 42".getBytes();
    private static final int SIG_ALG_RSA_PKCS1_V15_SHA256 = 259;

    private ApkV2Signer() {
    }

    public static byte[] signApkV2(byte[] bArr, byte[] bArr2, byte[] bArr3) throws Exception {
        return signApkV2(bArr, KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(bArr2)), bArr3);
    }

    public static byte[] signApkV2(byte[] bArr, PrivateKey privateKey, byte[] bArr2) throws Exception {
        int iFindEocdOffset = findEocdOffset(bArr);
        if (iFindEocdOffset < 0) {
            throw new IOException("ZIP EOCD not found");
        }
        ByteBuffer byteBufferOrder = ByteBuffer.wrap(bArr).order(ByteOrder.LITTLE_ENDIAN);
        int i = byteBufferOrder.getInt(iFindEocdOffset + 12);
        int i2 = byteBufferOrder.getInt(iFindEocdOffset + 16);
        if (i2 < 0 || i2 + i > iFindEocdOffset) {
            throw new IOException("Invalid ZIP Central Directory offsets");
        }
        byte[] bArrSlice = slice(bArr, 0, i2);
        byte[] bArrSlice2 = slice(bArr, i2, i);
        byte[] bArrSlice3 = slice(bArr, iFindEocdOffset, bArr.length - iFindEocdOffset);
        byte[] bArrConcat = concat(encodeLengthPrefixed(encodeLengthPrefixed(concat(int32Le(SIG_ALG_RSA_PKCS1_V15_SHA256), encodeLengthPrefixed(computeContentDigest(bArrSlice, bArrSlice2, bArrSlice3))))), encodeLengthPrefixed(encodeLengthPrefixed(bArr2)), encodeLengthPrefixed(new byte[0]));
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey);
        signature.update(bArrConcat);
        byte[] bArrEncodeLengthPrefixed = encodeLengthPrefixed(encodeLengthPrefixed(concat(encodeLengthPrefixed(bArrConcat), encodeLengthPrefixed(encodeLengthPrefixed(concat(int32Le(SIG_ALG_RSA_PKCS1_V15_SHA256), encodeLengthPrefixed(signature.sign())))), encodeLengthPrefixed(extractPublicKeyFromCert(bArr2)))));
        byte[] bArrConcat2 = concat(int64Le(4 + ((long) bArrEncodeLengthPrefixed.length)), int32Le(APK_SIG_BLOCK_ID_V2), bArrEncodeLengthPrefixed);
        long length = ((long) bArrConcat2.length) + 8 + ((long) MAGIC.length);
        byte[] bArrConcat3 = concat(int64Le(length), bArrConcat2, int64Le(length), MAGIC);
        byte[] bArr3 = (byte[]) bArrSlice3.clone();
        ByteBuffer.wrap(bArr3).order(ByteOrder.LITTLE_ENDIAN).putInt(16, i2 + bArrConcat3.length);
        return concat(bArrSlice, bArrConcat3, bArrSlice2, bArr3);
    }

    private static byte[] extractPublicKeyFromCert(byte[] bArr) throws Exception {
        return CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(bArr)).getPublicKey().getEncoded();
    }

    private static byte[] computeContentDigest(byte[] bArr, byte[] bArr2, byte[] bArr3) throws Exception {
        ArrayList arrayList = new ArrayList();
        MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
        for (byte[] bArr4 : new byte[][]{bArr, bArr2, bArr3}) {
            int i = 0;
            while (i < bArr4.length) {
                int iMin = Math.min(CHUNK_SIZE, bArr4.length - i);
                messageDigest.reset();
                messageDigest.update((byte) -91);
                messageDigest.update(int32Le(iMin));
                messageDigest.update(bArr4, i, iMin);
                arrayList.add(messageDigest.digest());
                i += iMin;
            }
        }
        messageDigest.reset();
        messageDigest.update((byte) 90);
        messageDigest.update(int32Le(arrayList.size()));
        for (int i2 = 0; i2 < arrayList.size(); i2++) {
            messageDigest.update((byte[]) arrayList.get(i2));
        }
        return messageDigest.digest();
    }

    private static int findEocdOffset(byte[] bArr) {
        int iMax = Math.max(0, bArr.length - 65557);
        for (int length = bArr.length - 22; length >= iMax; length--) {
            if (bArr[length] == 80 && bArr[length + 1] == 75 && bArr[length + 2] == 5 && bArr[length + 3] == 6) {
                return length;
            }
        }
        return -1;
    }

    private static byte[] slice(byte[] bArr, int i, int i2) {
        byte[] bArr2 = new byte[i2];
        System.arraycopy(bArr, i, bArr2, 0, i2);
        return bArr2;
    }

    private static byte[] encodeLengthPrefixed(byte[] bArr) {
        return concat(int32Le(bArr.length), bArr);
    }

    private static byte[] int32Le(int i) {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(i).array();
    }

    private static byte[] int64Le(long j) {
        return ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(j).array();
    }

    private static byte[] concat(byte[]... bArr) {
        int length = 0;
        for (byte[] bArr2 : bArr) {
            length += bArr2.length;
        }
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(length);
        for (int i = 0; i < bArr.length; i++) {
            byteArrayOutputStream.write(bArr[i], 0, bArr[i].length);
        }
        return byteArrayOutputStream.toByteArray();
    }
}
