package com.manageengine.ads.fw.authentication.twofactor;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.persistence.DataObject;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Calendar;
import java.util.Hashtable;
import java.util.TimeZone;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import org.apache.commons.codec.binary.Base32;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class ADSTwoFactorTOTPUtil {
   public static final Long[] DIGITS_POWER = new Long[]{1L, 10L, 100L, 1000L, 10000L, 100000L, 1000000L, 10000000L, 100000000L};
   public static final int MAX_ALLOWED_VARIANCE = 5;
   public static final int MAX_TOTP_TIME_STEP = 60;

   public static JSONObject getNewKey(int digits, int timeout, String algorithm, String accountName) throws Exception {
      JSONObject jObject = new JSONObject();
      String issuer = getTOTPIssuerName();
      issuer = issuer.trim().replace(" ", "");
      byte[] buffer = new byte[15];
      new SecureRandom().nextBytes(buffer);
      String secret = new String(new Base32().encode(buffer));
      jObject.put("AUTH_SECRET_KEY", secret);
      String secretkey = "otpauth://totp/"
         + issuer
         + ":"
         + URLEncoder.encode(accountName.trim().replace(" ", ""))
         + "?secret="
         + secret
         + "&issuer="
         + issuer
         + "&algorithm="
         + algorithm
         + "&period="
         + timeout
         + "&digits="
         + digits;
      String qrCodeImage = getQRImageAsString(secretkey, 150);
      jObject.put("PATH", "data:image/png;base64," + qrCodeImage);
      return jObject;
   }

   public static JSONObject getNewKey(String accountName) throws Exception {
      return getNewKey(6, 30, "SHA1", accountName);
   }

   public static JSONObject checkTOTPValidity(String secretKey, long code, long time, int digits, int timeout, String algorithm, int variance) throws Exception {
      JSONObject result = new JSONObject();
      result.put("STATUS", false);
      long timeUnit = time / 1000L / timeout;
      byte[] secretBytes = new Base32().decode(secretKey);

      for (int i = -variance; i <= variance; i++) {
         if (code == getCode(secretBytes, timeUnit + i, algorithm, digits)) {
            result.put("STATUS", true);
            result.put("VERIFIED_TIMESTAMP", time + timeout * i * 1000);
            return result;
         }
      }

      return result;
   }

   public static JSONObject checkTOTPValidity(String secretKey, long code, long time, int varience) throws Exception {
      return checkTOTPValidity(secretKey, code, time, 6, 30, "SHA1", varience);
   }

   private static long getCode(byte[] secret, long timeUnit, String algorithm, int codeDigits) throws NoSuchAlgorithmException, InvalidKeyException {
      ByteBuffer buffer = ByteBuffer.allocate(8);
      buffer.putLong(timeUnit);
      byte[] timeBytes = buffer.array();
      Mac hmac = Mac.getInstance("Hmac" + algorithm);
      SecretKeySpec macKey = new SecretKeySpec(secret, "RAW");
      hmac.init(macKey);
      byte[] hash = hmac.doFinal(timeBytes);
      int offset = hash[hash.length - 1] & 15;
      long truncatedHash = hash[offset] & 127;

      for (int i = 1; i < 4; i++) {
         truncatedHash <<= 8;
         truncatedHash |= hash[offset + i] & 255;
      }

      return truncatedHash % DIGITS_POWER[codeDigits];
   }

   private static String getQRImageAsString(String secretkey, int qrSize) throws WriterException, IOException {
      String imageFormat = "jpg";
      Hashtable hints = new Hashtable();
      hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
      QRCodeWriter QRWrite = new QRCodeWriter();
      BitMatrix bm = null;
      bm = QRWrite.encode(secretkey, BarcodeFormat.QR_CODE, qrSize, qrSize, hints);
      int width = bm.getWidth();
      int height = bm.getHeight();
      BufferedImage image = new BufferedImage(width, height, 1);
      image.createGraphics();
      Graphics2D graphics = (Graphics2D)image.getGraphics();
      graphics.setColor(Color.WHITE);
      graphics.fillRect(0, 0, width, height);
      graphics.setColor(Color.BLACK);

      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            if (bm.get(x, y)) {
               graphics.fillRect(x, y, 1, 1);
            }
         }
      }

      graphics.dispose();
      ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
      ImageIO.write(image, imageFormat, outputStream);
      return Base64.encodeBase64String(outputStream.toByteArray());
   }

   public static String getTOTPAccountName(String loginname, String domainName, String accountNameFormat) throws Exception {
      ProductDataProvider productData = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
      return productData.getTOTPAccountName(loginname.trim(), domainName.trim(), accountNameFormat.trim());
   }

   public static String getTOTPAccountName(String loginname, String domainName) throws Exception {
      return getTOTPAccountName(loginname, domainName, "%userName%%@%%domainDNSName%");
   }

   public static String getTOTPIssuerName() throws Exception {
      ProductDataProvider productData = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
      return productData.getTOTPIssuerName();
   }

   public static Boolean isTOTPUsed(String inputTotp, int variance, long currentTime, int totpTimeStep, long modeId, String loginName, String domainName) throws Exception {
      long currentTotpValidityTime = (long)Math.floor(currentTime / 1000L) - (variance > 0 ? totpTimeStep * (variance + 1) : totpTimeStep);
      Criteria usedotpCheckcriteria = new Criteria(Column.getColumn("ADSTFAClaimedOTPBuffer", "LOGIN_NAME"), loginName, 0, false);
      usedotpCheckcriteria = usedotpCheckcriteria.and(new Criteria(Column.getColumn("ADSTFAClaimedOTPBuffer", "DOMAIN_NAME"), domainName, 0, false));
      usedotpCheckcriteria = usedotpCheckcriteria.and(new Criteria(Column.getColumn("ADSTFAClaimedOTPBuffer", "MODE_ID"), modeId, 0));
      usedotpCheckcriteria = usedotpCheckcriteria.and(new Criteria(Column.getColumn("ADSTFAClaimedOTPBuffer", "OTP"), inputTotp, 0));
      usedotpCheckcriteria = usedotpCheckcriteria.and(new Criteria(Column.getColumn("ADSTFAClaimedOTPBuffer", "TIME_STAMP"), currentTotpValidityTime, 5));
      DataObject dobj = CommonUtil.getPersistence().get("ADSTFAClaimedOTPBuffer", usedotpCheckcriteria);
      return !dobj.isEmpty() ? true : false;
   }

   public static void addUsedTOTPToBuffer(String loginName, String domainName, Long modeId, Long timeStamp, String code) throws Exception {
      JSONObject otpBufferDetails = new JSONObject();
      otpBufferDetails.put("LOGIN_NAME", loginName);
      otpBufferDetails.put("DOMAIN_NAME", domainName);
      otpBufferDetails.put("MODE_ID", modeId);
      otpBufferDetails.put("TIME_STAMP", (long)Math.floor(timeStamp / 1000L));
      otpBufferDetails.put("OTP", code);
      DBUtil.addRow("ADSTFAClaimedOTPBuffer", otpBufferDetails);
   }

   public static void clearUsedTOTPBuffer() throws Exception {
      Calendar cal = Calendar.getInstance();
      cal.setTimeZone(TimeZone.getTimeZone(TimeUtil.getConfiguredTimeZone()));
      long currentTime = cal.getTimeInMillis();
      long currentTotpValidityTime = (long)Math.floor(currentTime / 1000L) - 360L;
      Criteria crit = new Criteria(Column.getColumn("ADSTFAClaimedOTPBuffer", "TIME_STAMP"), currentTotpValidityTime, 6);
      DeleteQuery deleteQuery = new DeleteQueryImpl("ADSTFAClaimedOTPBuffer");
      deleteQuery.setCriteria(crit);
      DBHandler.getPersistenceObject().delete(deleteQuery);
   }

   public static void clearUsedTOTPBuffer(String loginName, String domainName) throws Exception {
      Criteria clearUsedTOTPCriteria = new Criteria(Column.getColumn("ADSTFAClaimedOTPBuffer", "LOGIN_NAME"), loginName, 0, false);
      clearUsedTOTPCriteria = clearUsedTOTPCriteria.and(new Criteria(Column.getColumn("ADSTFAClaimedOTPBuffer", "DOMAIN_NAME"), domainName, 0, false));
      DeleteQuery deleteQuery = new DeleteQueryImpl("ADSTFAClaimedOTPBuffer");
      deleteQuery.setCriteria(clearUsedTOTPCriteria);
      DBHandler.getPersistenceObject().delete(deleteQuery);
   }
}
