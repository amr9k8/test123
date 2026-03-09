package com.adventnet.sym.adsm.common.server.sms;

import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.SimpleTimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;
import sun.misc.BASE64Encoder;

public class SSPCustomSMSProvider implements com.manageengine.ads.fw.sms.SMSProvider {
   private static Logger logger = Logger.getLogger(SMSAction.class.getName());
   private Properties providerProps = null;
   private Properties msgProps = null;
   private String deliveryStatus = null;
   private String errorCode = null;
   private String userName = null;
   private String password = null;
   private String apiId = null;
   private String successResponse = null;
   private Socket smppConnection;
   private DataInputStream in;
   private DataOutputStream out;
   private byte[] bindOrSubmitBytes;
   public int sequenceNumber = 1;
   private int requestlength;
   private String sourceAddr = "";
   private String customESMESysType = "";
   private int sourceAddrTon = 0;
   private int sourceAddrNpi = 0;
   private int destAddrTon = 0;
   private int destAddrNpi = 0;
   private int smppSupportedTime = 5;
   private int esmeBindType = 2;
   private static final int SMPP_UCS2_ENCODING = 8;
   private static final int SMPP_GSM7_ENCODING = 0;
   protected static HashMap<String, Byte> defaultEncodeMap = new HashMap<>();
   private static final Object[][] GSM_CHARACTERS = new Object[][]{
      {"@", new Byte((byte)0)},
      {"£", new Byte((byte)1)},
      {"$", new Byte((byte)2)},
      {"¥", new Byte((byte)3)},
      {"è", new Byte((byte)4)},
      {"é", new Byte((byte)5)},
      {"ù", new Byte((byte)6)},
      {"ì", new Byte((byte)7)},
      {"ò", new Byte((byte)8)},
      {"Ç", new Byte((byte)9)},
      {"\n", new Byte((byte)10)},
      {"Ø", new Byte((byte)11)},
      {"ø", new Byte((byte)12)},
      {"\r", new Byte((byte)13)},
      {"Å", new Byte((byte)14)},
      {"å", new Byte((byte)15)},
      {"Δ", new Byte((byte)16)},
      {"_", new Byte((byte)17)},
      {"Φ", new Byte((byte)18)},
      {"Γ", new Byte((byte)19)},
      {"Λ", new Byte((byte)20)},
      {"Ω", new Byte((byte)21)},
      {"Π", new Byte((byte)22)},
      {"Ψ", new Byte((byte)23)},
      {"Σ", new Byte((byte)24)},
      {"Θ", new Byte((byte)25)},
      {"Ξ", new Byte((byte)26)},
      {"\u001b", new Byte((byte)27)},
      {"Æ", new Byte((byte)28)},
      {"æ", new Byte((byte)29)},
      {"ß", new Byte((byte)30)},
      {"É", new Byte((byte)31)},
      {" ", new Byte((byte)32)},
      {"!", new Byte((byte)33)},
      {"\"", new Byte((byte)34)},
      {"#", new Byte((byte)35)},
      {"¤", new Byte((byte)36)},
      {"%", new Byte((byte)37)},
      {"&", new Byte((byte)38)},
      {"'", new Byte((byte)39)},
      {"(", new Byte((byte)40)},
      {")", new Byte((byte)41)},
      {"*", new Byte((byte)42)},
      {"+", new Byte((byte)43)},
      {",", new Byte((byte)44)},
      {"-", new Byte((byte)45)},
      {".", new Byte((byte)46)},
      {"/", new Byte((byte)47)},
      {"0", new Byte((byte)48)},
      {"1", new Byte((byte)49)},
      {"2", new Byte((byte)50)},
      {"3", new Byte((byte)51)},
      {"4", new Byte((byte)52)},
      {"5", new Byte((byte)53)},
      {"6", new Byte((byte)54)},
      {"7", new Byte((byte)55)},
      {"8", new Byte((byte)56)},
      {"9", new Byte((byte)57)},
      {":", new Byte((byte)58)},
      {";", new Byte((byte)59)},
      {"<", new Byte((byte)60)},
      {"=", new Byte((byte)61)},
      {">", new Byte((byte)62)},
      {"?", new Byte((byte)63)},
      {"¡", new Byte((byte)64)},
      {"A", new Byte((byte)65)},
      {"B", new Byte((byte)66)},
      {"C", new Byte((byte)67)},
      {"D", new Byte((byte)68)},
      {"E", new Byte((byte)69)},
      {"F", new Byte((byte)70)},
      {"G", new Byte((byte)71)},
      {"H", new Byte((byte)72)},
      {"I", new Byte((byte)73)},
      {"J", new Byte((byte)74)},
      {"K", new Byte((byte)75)},
      {"L", new Byte((byte)76)},
      {"M", new Byte((byte)77)},
      {"N", new Byte((byte)78)},
      {"O", new Byte((byte)79)},
      {"P", new Byte((byte)80)},
      {"Q", new Byte((byte)81)},
      {"R", new Byte((byte)82)},
      {"S", new Byte((byte)83)},
      {"T", new Byte((byte)84)},
      {"U", new Byte((byte)85)},
      {"V", new Byte((byte)86)},
      {"W", new Byte((byte)87)},
      {"X", new Byte((byte)88)},
      {"Y", new Byte((byte)89)},
      {"Z", new Byte((byte)90)},
      {"Ä", new Byte((byte)91)},
      {"Ö", new Byte((byte)92)},
      {"Ñ", new Byte((byte)93)},
      {"Ü", new Byte((byte)94)},
      {"§", new Byte((byte)95)},
      {"¿", new Byte((byte)96)},
      {"a", new Byte((byte)97)},
      {"b", new Byte((byte)98)},
      {"c", new Byte((byte)99)},
      {"d", new Byte((byte)100)},
      {"e", new Byte((byte)101)},
      {"f", new Byte((byte)102)},
      {"g", new Byte((byte)103)},
      {"h", new Byte((byte)104)},
      {"i", new Byte((byte)105)},
      {"j", new Byte((byte)106)},
      {"k", new Byte((byte)107)},
      {"l", new Byte((byte)108)},
      {"m", new Byte((byte)109)},
      {"n", new Byte((byte)110)},
      {"o", new Byte((byte)111)},
      {"p", new Byte((byte)112)},
      {"q", new Byte((byte)113)},
      {"r", new Byte((byte)114)},
      {"s", new Byte((byte)115)},
      {"t", new Byte((byte)116)},
      {"u", new Byte((byte)117)},
      {"v", new Byte((byte)118)},
      {"w", new Byte((byte)119)},
      {"x", new Byte((byte)120)},
      {"y", new Byte((byte)121)},
      {"z", new Byte((byte)122)},
      {"ä", new Byte((byte)123)},
      {"ö", new Byte((byte)124)},
      {"ñ", new Byte((byte)125)},
      {"ü", new Byte((byte)126)},
      {"à", new Byte((byte)127)}
   };

   public void setSMSProperties(Properties providerProps, Properties msgProps) {
      try {
         logger.log(Level.INFO, "SSPCustomSMSProvider : SetSMSProperties");
         this.providerProps = providerProps;
         this.msgProps = msgProps;
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public void sendSMS() {
      try {
         JSONObject accessParam = new JSONObject(this.providerProps.getProperty("ACCESS_PARAM"));
         String customSMSType = accessParam.optString("CUSTOM_SMS_TYPE", null);
         if ("HTTP".equalsIgnoreCase(customSMSType)) {
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Calling sendHTTPSMS");
            this.sendHTTPSMS(accessParam);
         } else if ("SMTP".equalsIgnoreCase(customSMSType)) {
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Calling sendSMTPSMS");
            this.sendSMTPSMS(accessParam);
         } else {
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Calling sendSMTPSMS");
            this.sendSMPPSMS(accessParam);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
         logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Exception while Send SMS using URL");
      }
   }

   public void sendHTTPSMS(JSONObject accessParam) {
      OutputStreamWriter wr = null;
      BufferedReader rd = null;

      try {
         try {
            String urlForSMS = accessParam.optString("CUSTOM_SMS_URL", null);
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : CUSTOM SMS HTTP URL " + urlForSMS);
            boolean isPost = false;
            if ("POST".equalsIgnoreCase(accessParam.optString("CUSTOM_HTTP_METHOD"))) {
               isPost = true;
            }

            boolean unicode = accessParam.optBoolean("MESSAGE_INTO_UNICODE");
            String encodeMsg = accessParam.optString("ENCODE_MESSAGE");
            if ("".equals(encodeMsg)) {
               encodeMsg = Boolean.toString(false);
            } else if (!"false".equals(encodeMsg)) {
               String encodingType = ADSSPPersUtil.getSyMParameter("HTTP_SMS_ENCODING_TYPE");
               encodeMsg = !"".equals(encodingType) && encodingType != null ? encodingType : "UTF-8";
            }

            String message = this.msgProps.getProperty("MESSAGE");
            String[] numbers = (String[])this.msgProps.get("NUMBERS");
            String successResp = accessParam.optString("SUCCESS_RESPONSE");
            String failureResp = accessParam.optString("FAILURE_RESPONSE");
            Hashtable prop = new Hashtable();
            prop.put(
               "message", unicode ? StrUtil.stringToHex(message) : (!"false".equalsIgnoreCase(encodeMsg) ? URLEncoder.encode(message, encodeMsg) : message)
            );
            prop.put("mobNo", StrUtil.getFormatedNumber(numbers[0], "HTTPCustomSMS"));
            prop.put("uniqueId", String.valueOf(new SecureRandom().nextInt(Integer.MAX_VALUE)));
            SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
            df.setTimeZone(new SimpleTimeZone(0, "GMT"));
            Calendar cal = Calendar.getInstance();
            cal.setTimeZone(new SimpleTimeZone(0, "GMT"));
            String currentTime = df.format(cal.getTime());
            prop.put("currentTime", currentTime);
            cal.add(12, 30);
            String expiryTime = df.format(cal.getTime());
            prop.put("expiryTime", expiryTime);
            String data = this.getMacro(accessParam.optString("URL_PARAMETERS", null), prop);
            urlForSMS = this.getMacro(urlForSMS, prop);
            HttpURLConnection conn = null;
            if (isPost) {
               logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Calling Post Method");
               Boolean sendParamsinUrlForPost = Boolean.valueOf(ADSSPPersUtil.getSyMParameter("SEND_PARAMS_IN_URL_FOR_POST"));
               URL url = sendParamsinUrlForPost ? new URL(urlForSMS + "?" + data) : new URL(urlForSMS);
               logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Sending Params in URL for POST :" + sendParamsinUrlForPost);
               conn = ADSURLConnection.openADSURLGetConnection(url);
               conn.setDoOutput(true);
               conn.setDoInput(true);
               conn.setUseCaches(false);
            } else {
               if (!"false".equalsIgnoreCase(encodeMsg)) {
                  data = accessParam.optString("URL_PARAMETERS", null);
               }

               logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Calling Get Method");
               URI uri = new URI(
                  urlForSMS.substring(0, urlForSMS.indexOf(58)), urlForSMS.substring(urlForSMS.indexOf(58) + 1, urlForSMS.length()) + "?" + data, null
               );
               URL url;
               if (!"false".equalsIgnoreCase(encodeMsg)) {
                  String urlString = uri.toString().replaceAll("(?i)%25message%25", "%message%").replaceAll("(?i)%25mobNo%25", "%mobNo%");
                  urlString = this.getMacro(urlString, prop);
                  url = new URL(urlString);
               } else {
                  url = uri.toURL();
               }

               conn = ADSURLConnection.openADSURLGetConnection(url);
               conn.setRequestMethod("GET");
            }

            String reqHeaderValues = accessParam.optString("REQUEST_HEADERS");
            reqHeaderValues = this.getMacro(reqHeaderValues, prop);
            logger.log(Level.FINE, "SSPCustomSMSProvider SMS : reqHeaderValues: " + reqHeaderValues);

            for (String reqHeaderValue : reqHeaderValues.split("\n")) {
               reqHeaderValue = reqHeaderValue.trim();
               if (reqHeaderValue.indexOf(58) > 0 && reqHeaderValue.indexOf(58) < reqHeaderValue.length() - 1) {
                  String headerKey = reqHeaderValue.substring(0, reqHeaderValue.indexOf(58));
                  String headerValue = reqHeaderValue.substring(reqHeaderValue.indexOf(58) + 1);
                  conn.setRequestProperty(headerKey, headerValue);
                  logger.log(Level.FINE, "SSPCustomSMSProvider SMS : Valid Header " + headerKey + " : " + headerValue);
               }
            }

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

            String resultMsg = null;
            int responseCode = 404;
            String type = SMSErrorHandler.getProviderName("Custom", accessParam.optString("CUSTOM_SMS_TYPE", null));

            try {
               if (isPost) {
                  wr = new OutputStreamWriter(conn.getOutputStream());
                  wr.write(data);
                  wr.flush();
               }

               responseCode = conn.getResponseCode();
               logger.log(Level.INFO, "SSPCustomSMSProvider SMS : The Response Code  after Sending the SMS : " + responseCode);
               InputStream isr = responseCode >= 200 && responseCode < 300 ? conn.getInputStream() : conn.getErrorStream();
               rd = new BufferedReader(new InputStreamReader(isr));
               StringBuilder result = new StringBuilder("");

               String line;
               while ((line = rd.readLine()) != null) {
                  result.append(line);
               }

               String response = result.toString();
               logger.log(Level.INFO, "SSPCustomSMSProvider SMS : The Response after Sending the SMS : " + response);
               if (responseCode >= 200 && responseCode < 300) {
                  resultMsg = this.getStatusMessage(response, successResp, failureResp, "SUCCESS");
               } else {
                  resultMsg = this.getStatusMessage(response, successResp, failureResp, "FAILURE");
                  if (!"SUCCESS".equalsIgnoreCase(resultMsg) && SMSErrorHandler.getDescriptionFromErrorCode(String.valueOf(responseCode), type) != null) {
                     resultMsg = SMSErrorHandler.getDescriptionFromErrorCode(String.valueOf(responseCode), type);
                  }
               }

               logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Customized message : " + resultMsg);
            } catch (Exception var42) {
               logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Exception while send SMS using HTTP is : " + var42);
               var42.printStackTrace();
               if (var42 instanceof ConnectException) {
                  this.errorCode = "adssp.admin.server_settings.http_bloked_by_firewall";
                  return;
               }

               if (var42 instanceof UnknownHostException) {
                  this.errorCode = "adssp.sms_gateway.custom.unknown_host";
                  return;
               } else {
                  if (SMSErrorHandler.getDescriptionFromErrorCode(String.valueOf(responseCode), type) != null) {
                     this.errorCode = SMSErrorHandler.getDescriptionFromErrorCode(String.valueOf(responseCode), type);
                  } else {
                     this.errorCode = var42.getMessage();
                     if (this.errorCode != null
                        && this.errorCode
                              .indexOf(
                                 "sun.security.validator.ValidatorException: PKIX path building failed: sun.security.provider.certpath.SunCertPathBuilderException:"
                              )
                           > -1) {
                        this.errorCode = "adssp.admin.server_settings.not_trusted_sms_server_cert";
                        return;
                     }
                  }

                  return;
               }
            }

            if (resultMsg != null && "SUCCESS".equalsIgnoreCase(resultMsg)) {
               this.errorCode = "00000003";
               return;
            }

            this.errorCode = StrUtil.htmlEscape(resultMsg.length() > 150 ? resultMsg.substring(0, 147) + "..." : resultMsg);
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : ErrorCode in Sending SMS is " + this.errorCode);
         } catch (Exception var43) {
            var43.printStackTrace();
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Exception while Send SMS using URL");
            this.errorCode = "adssp.common.custom.message_failed";
         }
      } finally {
         if (wr != null) {
            try {
               wr.close();
            } catch (Exception var41) {
               var41.printStackTrace();
            }
         }

         if (rd != null) {
            try {
               rd.close();
            } catch (Exception var40) {
               var40.printStackTrace();
            }
         }
      }
   }

   public void sendSMTPSMS(JSONObject accessParam) {
      try {
         String resultMsg = "adssp.reset_unlock.accounts.status_msg_unable_send_code";
         String smsSmtpServerName = accessParam.optString("CUSTOM_MAIL_SERVER");
         String smsSmtpPortNumber = accessParam.optString("CUSTOM_MAIL_PORT");
         boolean isDowntimeSms = (Boolean)this.msgProps.getOrDefault("IS_DOWNTIME_SMS", false);
         boolean useMailSettings = smsSmtpServerName.equals("") || smsSmtpPortNumber.equals("");
         Properties mailServerProps;
         if (useMailSettings && !isDowntimeSms) {
            mailServerProps = ServerUtil.getMailServerSettings();
         } else {
            mailServerProps = new Properties();
            String smsSmtpUserName = accessParam.optString("CUSTOM_MAIL_USERNAME");
            String smsSmtpPassword = accessParam.optString("CUSTOM_MAIL_PASSWORD");
            String smsSmtpSecurityType = accessParam.optString("CUSTOM_SECURE_CONNECTION");
            mailServerProps.put("MAIL_SERVER", smsSmtpServerName);
            mailServerProps.put("SMTP_PORT", smsSmtpPortNumber);
            mailServerProps.put("MAIL_SERVER_USER", smsSmtpUserName);
            mailServerProps.put("MAIL_SERVER_PWD", smsSmtpPassword);
            mailServerProps.put("USE_SECURE_CONNECTION", smsSmtpSecurityType);
         }

         String propServerName = mailServerProps.getProperty("MAIL_SERVER");
         if (isDowntimeSms) {
            JSONObject mailServer = (JSONObject)this.msgProps.get("MAIL_SERVER");
            propServerName = mailServer.optString("SERVER_NAME");
            mailServerProps.put("MAIL_SERVER", mailServer.optString("SERVER_NAME"));
            mailServerProps.put("SMTP_PORT", mailServer.optString("PORT"));
            mailServerProps.put("MAIL_SERVER_USER", mailServer.optString("USER_NAME"));
            mailServerProps.put("MAIL_SERVER_PWD", mailServer.optString("PASSWORD"));
            mailServerProps.put("USE_SECURE_CONNECTION", mailServer.optString("CONNECTION_SECURITY"));
         }

         if (propServerName != null && !propServerName.equals("")) {
            String customMailFrom = accessParam.optString("CUSTOM_MAIL_FROM", null);
            String customMailTo = accessParam.optString("CUSTOM_MAIL_TO", null);
            String customMailSubject = accessParam.optString("CUSTOM_MAIL_SUBJECT");
            String customMailContent = accessParam.optString("CUSTOM_MAIL_CONTENT", null);
            String[] numbers = (String[])this.msgProps.get("NUMBERS");
            String message = StringUtil.htmlUnescape(this.msgProps.getProperty("MESSAGE"));
            Hashtable prop = new Hashtable();
            prop.put("message", message);
            prop.put("mobNo", StrUtil.getFormatedNumber(numbers[0], "SMTPCustomSMS"));
            mailServerProps.put("FROM_ADDRESS", customMailFrom);
            HashMap map = new HashMap();
            map.put("MAIL_SUBJECT", this.getMacro(customMailSubject, prop));
            map.put("MAIL_CONTENT", this.getMacro(customMailContent, prop));
            map.put("MAIL_IDS", new String[]{this.getMacro(customMailTo, prop)});
            map.put("IS_SMS", true);
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Sending message to " + this.getMacro(customMailTo, prop));

            try {
               JSONObject responseJSON = SendMailAPI.getSMSSMTPInstance().sendMailAndReturnJson(map, new Hashtable(), mailServerProps);
               resultMsg = responseJSON.optString("responseMsg", null);
               logger.log(Level.INFO, "SSPCustomSMSProvider SMS : The Response after Sending the SMS : " + resultMsg);
            } catch (Exception var18) {
               logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Exception while send SMS using SMTP is : " + var18);
               var18.printStackTrace();
               this.errorCode = var18.toString();
               return;
            }
         }

         if (resultMsg != null && resultMsg.indexOf("adssp.common.text.mail_sent_success") != -1) {
            this.errorCode = "00000003";
         } else {
            this.errorCode = resultMsg;
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : ErrorCode in Sending SMS is " + this.errorCode);
         }
      } catch (Exception var19) {
         var19.printStackTrace();
         logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Exception while Send SMS using SMTP");
         this.errorCode = "adssp.common.custom.message_failed";
      }
   }

   public void sendSMPPSMS(JSONObject accessParam) {
      OutputStreamWriter wr = null;
      BufferedReader rd = null;

      try {
         this.userName = accessParam.optString("SMPP_USER_NAME", null);
         this.password = accessParam.optString("SMPP_PASSWORD", null);
         this.apiId = this.providerProps.getProperty("API_ID");
         int smppPort = accessParam.optInt("SMPP_PORT_NUMBER");
         String smppHost = accessParam.optString("SMPP_SERVER_NAME", null);
         this.sourceAddr = accessParam.optString("SMPP_SOURCE_ADDRESS");
         this.customESMESysType = accessParam.optString("ESME_SYSTEM_TYPE", "");
         this.smppSupportedTime = accessParam.optInt("SMPP_TIME_OUT", 5);
         this.esmeBindType = accessParam.optInt("ESME_BIND_TYPE", 2);
         this.sourceAddrTon = accessParam.optInt("SOURCE_ADDRESS_TON");
         this.sourceAddrNpi = accessParam.optInt("SOURCE_ADDRESS_NPI");
         this.destAddrTon = accessParam.optInt("DESTINATION_ADDRESS_TON");
         this.destAddrNpi = accessParam.optInt("DESTINATION_ADDRESS_NPI");
         String[] numbers = (String[])this.msgProps.get("NUMBERS");
         String number = StrUtil.getFormatedNumber(numbers[0], "SMPPCustomSMS");
         String message = this.msgProps.getProperty("MESSAGE");

         try {
            String sysId = this.connectAndBind(smppHost, smppPort);
            if (sysId == null) {
               if (this.errorCode == null) {
                  this.errorCode = "adssp.common.custom.message_failed_smpp_bind_failed";
               }

               logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : ErrorCode in Sending SMS is " + this.errorCode);
               return;
            }

            String msgEncodingType = ADSSPPersUtil.getSyMParameter("SMS_SMPP_ENCODING_TYPE");
            msgEncodingType = msgEncodingType != null && "GSM7".equalsIgnoreCase(msgEncodingType) ? "GSM7" : "UCS2";
            byte[] encodedMsgBytes = this.encodeMessage(message, msgEncodingType);
            String messageId = this.submitMessage(number, encodedMsgBytes, "GSM7".equals(msgEncodingType) ? 0 : 8);
            if (messageId != null) {
               this.errorCode = "00000003";
            } else {
               this.errorCode = "adssp.common.custom.message_failed_smpp_submit_failed";
               logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : ErrorCode in Sending SMS is " + this.errorCode);
            }

            this.unBind();
            return;
         } catch (Exception var28) {
            logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Exception while send SMS using SMPP is : " + var28);
            var28.printStackTrace();
            this.errorCode = var28.getMessage();
         }
      } catch (Exception var29) {
         var29.printStackTrace();
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Exception while Send SMS using SMPP");
         this.errorCode = "adssp.common.custom.message_failed";
         return;
      } finally {
         if (wr != null) {
            try {
               wr.close();
            } catch (Exception var27) {
               var27.printStackTrace();
            }
         }

         if (rd != null) {
            try {
               rd.close();
            } catch (Exception var26) {
               var26.printStackTrace();
            }
         }
      }
   }

   public void unBind() {
      try {
         this.bindOrSubmitBytes = new byte[4];
         this.requestlength = 4;
         this.assignLength(this.requestlength);
         this.append(6);
         this.append(0);
         this.append(this.sequenceNumber);
         this.sequenceNumber++;
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : UnBinding Connection Starts");
         this.out.write(this.bindOrSubmitBytes);
         this.out.flush();
      } catch (Exception var10) {
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Error in un binding SMPP connection");
      } finally {
         try {
            this.smppConnection.close();
         } catch (Exception var9) {
            logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Error in closing socket  connection");
         }
      }
   }

   public String processBindOrSubmitResponse() {
      String sysOrMsgId = null;

      try {
         int reponseLength = this.in.readInt();
         if (reponseLength < 16 || reponseLength > 10240) {
            throw new Exception("adssp.common.custom.message_failed_smpp_invalid_response");
         }

         int responseCommandId = this.in.readInt();
         int responseCommandStatus = this.in.readInt();
         int responseSequenceNumber = this.in.readInt();
         logger.log(
            Level.INFO,
            "SSPCustomSMSProvider  SMS : reponseLength = "
               + reponseLength
               + " responseCommandId = "
               + responseCommandId
               + " responseCommandStatus = "
               + responseCommandStatus
               + " responseSequenceNumber = "
               + responseSequenceNumber
         );
         byte[] b = new byte[reponseLength];
         System.arraycopy(this.intToBytes(reponseLength), 0, b, 0, 4);
         System.arraycopy(this.intToBytes(responseCommandId), 0, b, 4, 4);
         System.arraycopy(this.intToBytes(responseCommandStatus), 0, b, 8, 4);
         System.arraycopy(this.intToBytes(responseSequenceNumber), 0, b, 12, 4);
         int unReadedLen = reponseLength - 16;
         int totalReaded = -1;
         synchronized (this.in) {
            int len = this.in.read(b, 16, unReadedLen);
            if (len != -1 && unReadedLen != len) {
               int j = this.in.read(b, 16 + len, unReadedLen - len);
               if (j == -1) {
                  totalReaded = len;
               } else {
                  totalReaded = len + j;
               }
            } else {
               totalReaded = len;
            }
         }

         if (totalReaded != unReadedLen) {
            throw new Exception("adssp.common.custom.message_failed_smpp_cant_read_response");
         }

         if (reponseLength > 16 && responseCommandStatus == 0) {
            sysOrMsgId = this.readCString(b);
         }

         if (responseCommandStatus == 0 && sysOrMsgId == null) {
            logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : responseCommandStatus is success but some SMPP Server sends Empty SystemID");
            sysOrMsgId = "Empty SystemID ";
         }

         if (responseCommandStatus != 0) {
            throw new ConnectException(String.valueOf(responseCommandStatus));
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Exception while send SMS using HTTP is : " + var14);
         var14.printStackTrace();
         this.deliveryStatus = var14.getMessage();
         this.errorCode = var14.getMessage();
      }

      return sysOrMsgId;
   }

   public String connectAndBind(String smppHost, int smppPort) throws Exception {
      String sysId = null;

      try {
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Connecting SMPP Socket Connection ");
         this.smppConnection = new Socket(smppHost, smppPort);
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : SMPP Connection Established for " + this.smppSupportedTime + " seconds");
         this.in = new DataInputStream(new BufferedInputStream(this.smppConnection.getInputStream(), 10240));
         this.out = new DataOutputStream(this.smppConnection.getOutputStream());
         this.smppConnection.setSoTimeout(this.smppSupportedTime * 1000);
         this.bindOrSubmitBytes = new byte[4];
         this.requestlength = 4;
         this.assignLength(this.requestlength);
         this.append(this.esmeBindType);
         this.append(0);
         this.append(this.sequenceNumber);
         this.sequenceNumber++;
         this.append(this.userName);
         this.append(this.password);
         this.append(this.customESMESysType);
         this.append((byte)52);
         this.append((byte)this.destAddrTon);
         this.append((byte)this.destAddrNpi);
         this.append((byte)0);
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Going to Bind ");
         this.out.write(this.bindOrSubmitBytes);
         this.out.flush();
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Successfully Bind is submitted, Reading resonse ");
         sysId = this.processBindOrSubmitResponse();
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Finished Response, SystemId = " + sysId);
      } catch (UnknownHostException var5) {
         throw new Exception("adssp.common.custom.message_failed_unknown_smpp_host");
      } catch (ConnectException var6) {
         throw new Exception("adssp.common.custom.message_failed_cannot_connect_smpp");
      } catch (Exception var7) {
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Exception while Submitting Bind and Getting response: " + var7);
         var7.printStackTrace();
      }

      return sysId;
   }

   public String submitMessage(String number, byte[] message, int encodingType) {
      String messageId = null;

      try {
         this.bindOrSubmitBytes = new byte[4];
         this.requestlength = 4;
         this.assignLength(this.requestlength);
         this.append(4);
         this.append(0);
         this.append(this.sequenceNumber);
         this.sequenceNumber++;
         this.append("");
         this.append((byte)this.sourceAddrTon);
         this.append((byte)this.sourceAddrNpi);
         this.append(this.sourceAddr);
         this.append((byte)this.destAddrTon);
         this.append((byte)this.destAddrNpi);
         this.append("" + number + "");
         this.append((byte)0);
         this.append((byte)0);
         this.append((byte)3);
         this.append((byte)0);
         this.append((String)null);
         this.append((byte)0);
         this.append((byte)0);
         this.append((byte)encodingType);
         this.append((byte)0);
         int messageByteLen = message.length;
         if (messageByteLen <= 254) {
            this.append((byte)messageByteLen);
            this.append(message);
         } else {
            this.append((byte)0);
            this.append(this.shortToBytes((short)1060));
            this.append(this.shortToBytes((short)messageByteLen));
            this.append(message);
         }

         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Going to Submit Message ");
         this.out.write(this.bindOrSubmitBytes);
         this.out.flush();
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Message is submitted,Reading response");
         messageId = this.processBindOrSubmitResponse();
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Finished response, MessageId = " + messageId);
      } catch (Exception var6) {
         logger.log(Level.INFO, "SSPCustomSMSProvider  SMS : Exception while Submitting MSG and Gettting response : " + var6);
         var6.printStackTrace();
      }

      return messageId;
   }

   public String readCString(byte[] bytes) {
      int i = 16;

      while (bytes[i] != 0) {
         i++;
      }

      int length = i - 16;
      return length == 0 ? null : new String(bytes, 16, length);
   }

   public void assignLength(int value) {
      byte[] intBytes = this.intToBytes(value);
      System.arraycopy(intBytes, 0, this.bindOrSubmitBytes, 0, 4);
   }

   public byte[] shortToBytes(short value) {
      return new byte[]{(byte)(value >> 8 & 0xFF), (byte)(value & 255)};
   }

   public byte[] intToBytes(int value) {
      return new byte[]{(byte)(value >> 24 & 0xFF), (byte)(value >> 16 & 0xFF), (byte)(value >> 8 & 0xFF), (byte)(value & 0xFF)};
   }

   public int append(int intValue) {
      return this.append(this.intToBytes(intValue));
   }

   public int append(byte[] b, int offset, int length) {
      int oldLength = this.requestlength;
      this.requestlength += length;
      int newCapacity = this.requestlength > this.bindOrSubmitBytes.length ? this.requestlength : this.bindOrSubmitBytes.length;
      if (newCapacity > this.bindOrSubmitBytes.length) {
         byte[] newByte = new byte[newCapacity];
         System.arraycopy(this.bindOrSubmitBytes, 0, newByte, 0, this.bindOrSubmitBytes.length);
         this.bindOrSubmitBytes = newByte;
      }

      System.arraycopy(b, offset, this.bindOrSubmitBytes, oldLength, length);
      this.assignLength(this.requestlength);
      return this.requestlength;
   }

   public int append(byte[] bytes) {
      return this.append(bytes, 0, bytes.length);
   }

   public int append(byte b) {
      return this.append(new byte[]{b});
   }

   public int append(String string, boolean nullTerminated) {
      if (string != null) {
         this.append(string.getBytes());
      }

      if (nullTerminated) {
         this.append((byte)0);
      }

      return this.requestlength;
   }

   public int append(String string) {
      return this.append(string, true);
   }

   public String getDeliveryStatus() {
      if ("00000003".equals(this.errorCode)) {
         this.deliveryStatus = "adssp.common.text.smssent";
      } else {
         this.deliveryStatus = this.errorCode != null ? this.errorCode : "adssp.common.custom.message_failed";
      }

      return this.deliveryStatus;
   }

   public String getStatusMessage(String statusMessage, String successResp, String failureResp, String defaultResponse) {
      String status = null;

      try {
         if (!"".equals(successResp) && statusMessage.indexOf(successResp) != -1) {
            status = "SUCCESS";
         } else if (!"".equals(failureResp) && statusMessage.indexOf(failureResp) != -1) {
            status = statusMessage;
         } else if ("SUCCESS".equalsIgnoreCase(defaultResponse)) {
            status = defaultResponse;
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : Response received " + statusMessage);
         } else {
            status = statusMessage;
            logger.log(Level.INFO, "SSPCustomSMSProvider SMS : SMS is Failed because of :  " + statusMessage);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return status;
   }

   private String getMacro(String message, Hashtable prop) {
      String[] macros = new String[]{"mobNo", "uniqueId", "currentTime", "expiryTime", "message"};

      for (String macro : macros) {
         String key = "%" + macro + "%";
         String value = prop.containsKey(macro) ? (String)prop.get(macro) : "";
         message = message.replaceAll(key, StrUtil.escapeSplChars(value));
         String keyInSensitive = "(?i)" + key;
         message = message.replaceAll(keyInSensitive, StrUtil.escapeSplChars(value));
      }

      return message;
   }

   public Boolean isMsgSent() {
      return true;
   }

   private byte[] encodeMessage(String message, String msgEncodingType) throws Exception {
      Boolean isGSMMessage = true;
      if (!"GSM7".equals(msgEncodingType)) {
         return message.getBytes("UTF-16BE");
      } else {
         int length = message.length();
         ByteArrayOutputStream out = new ByteArrayOutputStream();

         for (int i = 0; i < length; i++) {
            char c = message.charAt(i);
            if (!defaultEncodeMap.containsKey("" + c)) {
               isGSMMessage = false;
               break;
            }

            Byte b = defaultEncodeMap.get("" + c);
            out.write(b);
         }

         return isGSMMessage ? out.toByteArray() : message.getBytes("UTF-16BE");
      }
   }

   static {
      int len = GSM_CHARACTERS.length;

      for (int i = 0; i < len; i++) {
         Object[] map = GSM_CHARACTERS[i];
         defaultEncodeMap.put((String)map[0], (Byte)map[1]);
      }
   }
}
