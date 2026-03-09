package com.adventnet.sym.adsm.common.server.sms;

import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.adssp.server.util.CommonUtil;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import sun.misc.BASE64Encoder;

public class Clickatell implements com.manageengine.ads.fw.sms.SMSProvider {
   private static Logger logger = Logger.getLogger(SMSAction.class.getName());
   private Properties providerProps = null;
   private Properties msgProps = null;
   private String deliveryStatus = null;
   private String errorCode = null;
   private boolean unicode = true;
   List errorCodes = Arrays.asList(
      "001",
      "002",
      "003",
      "004",
      "005",
      "007",
      "101",
      "102",
      "103",
      "104",
      "105",
      "106",
      "107",
      "108",
      "109",
      "110",
      "111",
      "112",
      "113",
      "114",
      "115",
      "116",
      "120",
      "121",
      "122",
      "123",
      "128",
      "130",
      "201",
      "202",
      "301",
      "302",
      "901",
      "00000001",
      "401"
   );

   public void setSMSProperties(Properties providerProps, Properties msgProps) {
      try {
         logger.log(Level.INFO, "Clickatell : SetSMSProperties");
         this.providerProps = providerProps;
         this.msgProps = msgProps;
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in setSMSProperties method :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public void sendSMS() {
      OutputStreamWriter wr = null;
      BufferedReader rd = null;

      try {
         try {
            String userName = this.providerProps.getProperty("USER_NAME");
            String password = this.providerProps.getProperty("PASSWORD");
            String apiId = this.providerProps.getProperty("API_ID");
            String urlForSMS = this.providerProps.getProperty("ACCESS_PARAM");
            String[] numbers = (String[])this.msgProps.get("NUMBERS");
            String number = numbers[0];
            String message = this.msgProps.getProperty("MESSAGE");
            String data = "";
            data = data + "user=" + URLEncoder.encode(userName, "ISO-8859-1");
            data = data + "&password=" + URLEncoder.encode(password, "ISO-8859-1");
            data = data + "&api_id=" + apiId;
            data = data + "&to=" + StrUtil.getFormatedNumber(number, "Clickatell");
            this.unicode = StrUtil.isMultiByteString(message);
            if (this.unicode) {
               data = data + "&text=" + StrUtil.stringToHex(message);
               data = data + "&unicode=1";
            } else {
               data = data + "&text=" + URLEncoder.encode(message, "UTF-8");
               data = data + "&unicode=0";
            }

            data = data + "&concat=" + StrUtil.stringSplitCount(message, 63);
            HttpURLConnection conn = ADSURLConnection.openADSURLConnection(urlForSMS);
            if (this.providerProps.get("PROXY_SETTINGS") != null) {
               Properties proxySettings = (Properties)this.providerProps.get("PROXY_SETTINGS");
               System.setProperty("http.proxyHost", proxySettings.getProperty("SERVER_NAME"));
               System.setProperty("http.proxyPort", proxySettings.getProperty("PORT"));
               System.setProperty("https.proxyHost", proxySettings.getProperty("SERVER_NAME"));
               System.setProperty("https.proxyPort", proxySettings.getProperty("PORT"));
               BASE64Encoder encoder = new BASE64Encoder();
               String proxyUserName = proxySettings.getProperty("USER_NAME");
               if (proxyUserName != null && !proxyUserName.equals("")) {
                  String unameAndPwd = proxyUserName + ":" + proxySettings.getProperty("PASSWORD");
                  String encodedUserPwd = encoder.encode(unameAndPwd.getBytes());
                  conn.setRequestProperty("Proxy-Authorization", "Basic " + encodedUserPwd);
               }
            }

            String response = null;

            try {
               wr = new OutputStreamWriter(conn.getOutputStream());
               wr.write(data);
               wr.flush();
               rd = new BufferedReader(new InputStreamReader(conn.getInputStream()));
               StringBuilder result = new StringBuilder("");

               String line;
               while ((line = rd.readLine()) != null) {
                  result.append(line);
               }

               response = result.toString();
               logger.log(Level.INFO, "ClickATell SMS : The Response after Sending the SMS : " + response);
            } catch (Exception var21) {
               logger.log(Level.SEVERE, "ClickATell SMS : Exception while send SMS using HTTP is : " + var21.getMessage(), (Throwable)var21);
               this.errorCode = "401";
               return;
            }

            if (response != null && response.startsWith("ERR")) {
               this.errorCode = this.getErrorCode(response);
               logger.log(Level.INFO, "ClickATell SMS : ErrorCode in Sending SMS is " + this.errorCode);
               return;
            }

            this.errorCode = "00000003";
         } catch (Exception var22) {
            logger.log(Level.SEVERE, "ClickATell SMS : Exception while Send SMS using URL :: " + var22.getMessage(), (Throwable)var22);
            this.errorCode = "402";
         }
      } finally {
         CommonUtil.closeResources(new Object[]{wr, rd});
      }
   }

   public String getDeliveryStatus() {
      if (this.errorCode.equals("00000003")) {
         this.deliveryStatus = "adssp.common.text.smssent";
      } else {
         this.deliveryStatus = this.errorCode != null ? this.errorCode : "402";
      }

      return this.deliveryStatus;
   }

   private String getErrorCode(String errorString) {
      String errorcode = errorString.substring(errorString.indexOf(58) + 1);
      errorcode = errorcode.substring(0, 4);
      return errorcode.trim();
   }

   private String getTrimmedMessage() {
      return this.unicode ? StrUtil.truncate(this.msgProps.getProperty("MESSAGE"), 69) : StrUtil.truncate(this.msgProps.getProperty("MESSAGE"), 159);
   }

   public Boolean isMsgSent() {
      return !this.errorCodes.contains(this.errorCode);
   }
}
