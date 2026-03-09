package com.adventnet.sym.adsm.common.server.selfservice;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Properties;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base32;
import org.json.JSONObject;

public class MobileAuthHandler {
   public static JSONObject getKey(HttpServletRequest request) {
      JSONObject jObject = new JSONObject();
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      Locale locale = ResourceBundleMgr.getInstance().getClientLocale(1L, request);
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
      String issuer = rb.getString("adssp.mobile.auth.issuer");

      try {
         byte[] buffer = new byte[20];
         new SecureRandom().nextBytes(buffer);
         String secret = new String(new Base32().encode(buffer));
         jObject.put("AUTH_SECRET_KEY", secret);
         Properties prop = ADAuthHandler.getLoginUserDetails(loginId);
         String loginName = prop.getProperty("LOGIN_NAME");
         String domainName = prop.getProperty("LOGIN_DOMAIN_NAME");
         prop = UserUtil.getUserData(domainName, loginName);
         String guid = prop.getProperty("objectGUID");
         Hashtable hints = new Hashtable();
         hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
         loginName = loginName.replaceAll(" ", "%20");
         String secretkey = "otpauth://totp/" + issuer.trim() + ":" + loginName + "?secret=" + secret;
         QRCodeWriter QRWrite = new QRCodeWriter();
         BitMatrix bm = QRWrite.encode(secretkey, BarcodeFormat.QR_CODE, 200, 200, hints);
         BufferedImage image = new BufferedImage(200, 200, 1);
         BufferedImage finalImage = new BufferedImage(140, 140, 1);

         for (int y = 0; y < 200; y++) {
            for (int x = 0; x < 200; x++) {
               image.setRGB(x, y, bm.get(x, y) ? 0 : 16777215);
            }
         }

         Graphics g = finalImage.getGraphics();
         g.drawImage(image, 0, 0, 140, 140, 30, 30, 170, 170, null);
         g.dispose();
         jObject.put("AUTH_QR_CODE", image);
         String path = System.getProperty("server.home") + "/webapps/adssp/images/QR/" + guid + ".jpg";
         File outputfile = new File(path);
         if (!outputfile.exists()) {
            outputfile.mkdirs();
         }

         ImageIO.write(finalImage, "jpg", outputfile);
      } catch (Exception var22) {
         var22.printStackTrace();
      }

      return jObject;
   }

   private static long getCode(byte[] secret, long timeUnit) throws NoSuchAlgorithmException, InvalidKeyException {
      ByteBuffer buffer = ByteBuffer.allocate(8);
      buffer.putLong(timeUnit);
      byte[] timeBytes = buffer.array();
      Mac hmac = Mac.getInstance("HmacSHA1");
      SecretKeySpec macKey = new SecretKeySpec(secret, "RAW");
      hmac.init(macKey);
      byte[] hash = hmac.doFinal(timeBytes);
      int offset = hash[hash.length - 1] & 15;
      long truncatedHash = hash[offset] & 127;

      for (int i = 1; i < 4; i++) {
         truncatedHash <<= 8;
         truncatedHash |= hash[offset + i] & 255;
      }

      long var13;
      return var13 = truncatedHash % 1000000L;
   }

   public static boolean verifyCode(String secret, long code, long time, int variance) throws Exception {
      long timeUnit = time / 1000L / 30L;
      byte[] secretBytes = new Base32().decode(secret);

      for (int i = -variance; i <= variance; i++) {
         if (getCode(secretBytes, timeUnit + i) == code) {
            return true;
         }
      }

      return false;
   }

   public static String getRegisteredKey(Long loginId) {
      String tableName = "SSPMobileAuthenticator";

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         DataObject dobj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dobj.isEmpty()) {
            Row r = dobj.getFirstRow(tableName);
            return (String)r.get("SECRET_KEY");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public static String getMSRegisteredKey(Long loginId) {
      String tableName = "SSPMicrosoftAuthenticator";

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         DataObject dobj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dobj.isEmpty()) {
            Row r = dobj.getFirstRow(tableName);
            return (String)r.get("SECRET_KEY");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }
}
