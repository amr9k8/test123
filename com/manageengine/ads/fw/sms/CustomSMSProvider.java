package com.manageengine.ads.fw.sms;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Authenticator;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.PasswordAuthentication;
import java.net.Proxy;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.net.UnknownHostException;
import java.net.Proxy.Type;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLException;
import org.json.JSONObject;
import sun.net.www.protocol.http.AuthCacheImpl;
import sun.net.www.protocol.http.AuthCacheValue;

public class CustomSMSProvider implements SMSProvider {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static final int CONNECT_TIMEOUT = 20000;
   private Properties providerProps = null;
   private Properties msgProps = null;
   private String deliveryStatus = null;
   private String errorCode = null;
   private String userName = null;
   private String password = null;
   private String apiId = null;
   private String successResponse = null;
   private String sourceAddr = "";
   private String systemType = "";
   private Socket smppConnection;
   private DataInputStream in;
   private DataOutputStream out;
   private byte[] bindOrSubmitBytes;
   public int sequenceNumber = 1;
   private int requestlength;
   private int sourceAddrTon = 0;
   private int sourceAddrNpi = 0;
   private int destAddrTon = 0;
   private int destAddrNpi = 0;
   private int smppTimeOut = 0;
   private int esmeBindType = 0;

   @Override
   public void setSMSProperties(Properties providerProps, Properties msgProps) {
      try {
         logger.log(Level.INFO, "CustomSMSProvider : SetSMSProperties");
         this.providerProps = providerProps;
         this.msgProps = msgProps;
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }
   }

   @Override
   public void sendSMS() {
      try {
         JSONObject accessParam = new JSONObject(this.providerProps.getProperty("ACCESS_PARAM"));
         String customSMSType = accessParam.optString("CUSTOM_SMS_TYPE", null);
         if ("HTTP".equalsIgnoreCase(customSMSType)) {
            logger.log(Level.INFO, "CustomSMSProvider SMS : Calling sendHTTPSMS");
            this.sendHTTPSMS(accessParam);
         } else if ("SMTP".equalsIgnoreCase(customSMSType)) {
            logger.log(Level.INFO, "CustomSMSProvider SMS : Calling sendSMTPSMS");
            this.sendSMTPSMS(accessParam);
         } else {
            logger.log(Level.INFO, "CustomSMSProvider SMS : Calling sendSMTPSMS");
            this.sendSMPPSMS(accessParam);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "CustomSMSProvider SMS : Exception while Send SMS using URL: " + var3);
      }
   }

   public void sendHTTPSMS(JSONObject accessParam) {
      logger.log(Level.INFO, "sendHTTPSMS Method");
      OutputStreamWriter wr = null;
      BufferedReader rd = null;
      HttpURLConnection conn = null;

      try {
         try {
            String urlForSMS = accessParam.optString("CUSTOM_SMS_URL", null);
            logger.log(Level.INFO, "CustomSMSProvider SMS : CUSTOM SMS HTTP URL " + urlForSMS);
            boolean isPost = false;
            if ("POST".equalsIgnoreCase(accessParam.optString("CUSTOM_HTTP_METHOD"))) {
               logger.log(Level.FINE, "CustomSMSProvider SMS : HTTP SMS Post Method");
               isPost = true;
            }

            boolean unicode = accessParam.optBoolean("MESSAGE_INTO_UNICODE");
            String message = this.msgProps.getProperty("MESSAGE");
            String[] numbers = (String[])this.msgProps.get("NUMBERS");
            String successResp = accessParam.optString("SUCCESS_RESPONSE");
            String failureResp = accessParam.optString("FAILURE_RESPONSE");
            Hashtable prop = new Hashtable();
            prop.put("message", unicode ? StrUtil.stringToHex(message) : message);
            prop.put("mobNo", StrUtil.getFormatedNumber(numbers[0], "CustomSMS"));
            String data = this.getMacro(accessParam.optString("URL_PARAMETERS", null), prop);
            final Properties proxySettings = (Properties)this.providerProps.get("PROXY_SETTINGS");
            if (isPost) {
               logger.log(Level.INFO, "CustomSMSProvider SMS : Calling Post Method");
               URL url = new URL(urlForSMS);
               if (this.providerProps.get("PROXY_SETTINGS") != null) {
                  conn = (HttpURLConnection)url.openConnection(
                     new Proxy(Type.HTTP, new InetSocketAddress(proxySettings.getProperty("SERVER_NAME"), Integer.parseInt(proxySettings.getProperty("PORT"))))
                  );
               } else {
                  conn = (HttpURLConnection)url.openConnection();
               }

               conn.setDoOutput(true);
               conn.setDoInput(true);
            } else {
               logger.log(Level.INFO, "CustomSMSProvider SMS : Calling Get Method");
               URI uri = new URI(
                  urlForSMS.substring(0, urlForSMS.indexOf(58)), urlForSMS.substring(urlForSMS.indexOf(58) + 1, urlForSMS.length()) + "?" + data, null
               );
               URL url = uri.toURL();
               if (this.providerProps.get("PROXY_SETTINGS") != null) {
                  conn = (HttpURLConnection)url.openConnection(
                     new Proxy(Type.HTTP, new InetSocketAddress(proxySettings.getProperty("SERVER_NAME"), Integer.parseInt(proxySettings.getProperty("PORT"))))
                  );
               } else {
                  conn = (HttpURLConnection)url.openConnection();
               }

               conn.setRequestMethod("GET");
            }

            conn.setUseCaches(false);
            conn.setDefaultUseCaches(false);
            String reqHeaderValues = accessParam.optString("REQUEST_HEADERS");

            for (String reqHeaderValue : reqHeaderValues.split("\n")) {
               reqHeaderValue = reqHeaderValue.trim();
               if (reqHeaderValue.indexOf(58) > 0 && reqHeaderValue.indexOf(58) < reqHeaderValue.length() - 1) {
                  String headerKey = reqHeaderValue.substring(0, reqHeaderValue.indexOf(58));
                  String headerValue = reqHeaderValue.substring(reqHeaderValue.indexOf(58) + 1);
                  conn.setRequestProperty(headerKey, headerValue);
                  logger.log(Level.FINE, "CustomSMSProvider SMS : Valid Header " + headerKey + " : " + headerValue);
               }
            }

            if (this.providerProps.get("PROXY_SETTINGS") != null) {
               AuthCacheValue.setAuthCache(new AuthCacheImpl());
               if (proxySettings.getProperty("USER_NAME") != null && !proxySettings.getProperty("USER_NAME").equals("")) {
                  Authenticator.setDefault(new Authenticator() {
                     @Override
                     protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(proxySettings.getProperty("USER_NAME"), proxySettings.getProperty("PASSWORD").toCharArray());
                     }
                  });
               }

               String SMSTimeOut = CommonUtil.getProductParamValue("SMS_CONNECT_TIMEOUT");
               if (SMSTimeOut != null) {
                  conn.setConnectTimeout(Integer.parseInt(SMSTimeOut) * 1000);
               } else {
                  conn.setConnectTimeout(20000);
               }

               try {
                  conn.connect();
               } catch (Exception var49) {
                  logger.info("Exception while connecting to proxy : " + var49);
                  return;
               } finally {
                  Authenticator.setDefault(null);
               }
            }

            String resultMsg = null;

            try {
               if (isPost) {
                  wr = new OutputStreamWriter(conn.getOutputStream());
                  wr.write(data);
                  wr.flush();
               }

               int responseCode = conn.getResponseCode();
               logger.log(Level.INFO, "CustomSMSProvider SMS : The Response Code  after Sending the SMS : " + responseCode);
               InputStream isr = responseCode >= 200 && responseCode < 300 ? conn.getInputStream() : conn.getErrorStream();
               rd = new BufferedReader(new InputStreamReader(isr));
               StringBuilder result = new StringBuilder("");

               String line;
               while ((line = rd.readLine()) != null) {
                  result.append(line);
               }

               String response = result.toString();
               logger.log(Level.INFO, "CustomSMSProvider SMS : The Response after Sending the SMS : " + response);
               if (responseCode >= 200 && responseCode < 300) {
                  resultMsg = this.getStatusMessage(response, successResp, failureResp, "SUCCESS");
               } else {
                  resultMsg = this.getStatusMessage(response, successResp, failureResp, "FAILURE");
               }

               logger.log(Level.INFO, "CustomSMSProvider SMS : Customized message : " + resultMsg);
            } catch (Exception var51) {
               logger.log(Level.INFO, "CustomSMSProvider SMS : Exception while send SMS using HTTP is : " + var51);
               if (var51 instanceof ConnectException) {
                  this.errorCode = "ads.admin.server_settings.http_bloked_by_firewall";
                  return;
               }

               if (var51 instanceof UnknownHostException) {
                  this.errorCode = "ads.admin.server_settings.http_unknown_host";
                  return;
               } else {
                  if (var51 instanceof SSLException) {
                     this.errorCode = "ads.admin.server_settings.mail_settings_excep.unrecog_ssl";
                  } else {
                     this.errorCode = var51.getMessage();
                     if (this.errorCode != null
                        && this.errorCode
                              .indexOf(
                                 "sun.security.validator.ValidatorException: PKIX path building failed: sun.security.provider.certpath.SunCertPathBuilderException:"
                              )
                           > -1) {
                        this.errorCode = "ads.admin.server_settings.sms_settings.custom_not_trusted_sms_server_cert";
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

            this.errorCode = resultMsg;
            logger.log(Level.INFO, "CustomSMSProvider SMS : ErrorCode in Sending SMS is " + this.errorCode);
         } catch (Exception var52) {
            logger.log(Level.INFO, "CustomSMSProvider SMS : Exception while Send SMS using URL : " + var52);
            this.errorCode = "ads.admin.server_settings.sms_settings.message_failed";
         }
      } finally {
         if (wr != null) {
            try {
               wr.close();
            } catch (Exception var48) {
               logger.log(Level.INFO, "", (Throwable)var48);
            }
         }

         if (rd != null) {
            try {
               rd.close();
            } catch (Exception var47) {
               logger.log(Level.INFO, "", (Throwable)var47);
            }
         }
      }
   }

   public void sendSMTPSMS(JSONObject accessParam) {
      try {
         String resultMsg = "ads.reset_unlock.accounts.status_msg_unable_send_code";
         Boolean useMailSettings = accessParam.optBoolean("SMTP_SELECTION");
         String serverName = accessParam.optString("CUSTOM_MAIL_SERVER");
         String portNumber = accessParam.optString("CUSTOM_MAIL_PORT");
         String userName = accessParam.optString("CUSTOM_MAIL_USERNAME");
         String password = accessParam.optString("CUSTOM_MAIL_PASSWORD");
         String securityType = accessParam.optString("CUSTOM_SECURE_CONNECTION");
         String securityTypeid = null;
         String htmlFormat = "true";
         String customMailFrom = accessParam.optString("CUSTOM_MAIL_FROM", null);
         String customMailTo = accessParam.optString("CUSTOM_MAIL_TO", null);
         String customMailSubject = accessParam.optString("CUSTOM_MAIL_SUBJECT");
         String customMailContent = accessParam.optString("CUSTOM_MAIL_CONTENT", null);
         if (serverName != null && !serverName.equals("") || useMailSettings && MailHandler.isMailConfigured()) {
            String[] numbers = (String[])this.msgProps.get("NUMBERS");
            String message = this.msgProps.getProperty("MESSAGE");
            Hashtable prop = new Hashtable();
            prop.put("message", message);
            prop.put("mobNo", StrUtil.getFormatedNumber(numbers[0], "CustomSMS"));
            JSONObject mailServerProp;
            if (useMailSettings) {
               mailServerProp = MailHandler.getMailSettings();
            } else {
               mailServerProp = new JSONObject();
               mailServerProp.put("SERVER_NAME", serverName);
               mailServerProp.put("PORT", portNumber);
               mailServerProp.put("USER_NAME", userName);
               mailServerProp.put("PASSWORD", password);
               mailServerProp.put("CONNECTION_SECURITY", securityType);
               mailServerProp.put("ENABLE_HTML_FORMAT", htmlFormat);
            }

            JSONObject mailProps = new JSONObject();
            mailProps.put("FROM_MAIL_ID", customMailFrom);
            mailProps.put("TO_ADDRESSES", this.getMacro(customMailTo, prop));
            mailProps.put("SUBJECT", this.getMacro(customMailSubject, prop));
            mailProps.put("MESSAGE", this.getMacro(customMailContent, prop));
            logger.log(Level.INFO, "CustomSMSProvider SMS : Sending messsage to " + this.getMacro(customMailTo, prop));

            try {
               MailAction.sendMail(mailProps, mailServerProp);
               resultMsg = "ads.common.text.mail_sent_success";
            } catch (Exception var21) {
               logger.log(Level.INFO, "CustomSMSProvider SMS : Exception while send SMS using HTTP is : " + var21);
               resultMsg = var21.getMessage();
               this.errorCode = var21.getMessage();
               return;
            }

            logger.log(Level.INFO, "CustomSMSProvider SMS : The Response after Sending the SMS : " + resultMsg);
         }

         if (resultMsg != null && resultMsg.indexOf("ads.common.text.mail_sent_success") != -1) {
            this.errorCode = "00000003";
         } else {
            this.errorCode = resultMsg;
            logger.log(Level.INFO, "CustomSMSProvider SMS : ErrorCode in Sending SMS is " + this.errorCode);
         }
      } catch (Exception var22) {
         logger.log(Level.INFO, "CustomSMSProvider SMS : Exception while Send SMS using URL " + var22);
         var22.printStackTrace();
         this.errorCode = "Unexpected Error Occurred. Try again later.";
      }
   }

   @Override
   public String getDeliveryStatus() {
      if (this.errorCode.equals("00000003")) {
         this.deliveryStatus = "ads.common.text.smssent";
      } else {
         this.deliveryStatus = this.errorCode != null ? this.errorCode : "ads.admin.server_settings.sms_settings.message_failed";
      }

      return this.deliveryStatus;
   }

   public String getStatusMessage(String statusMessage, String successResp, String failureResp, String defaultResponse) {
      String status = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         if (!"".equals(successResp) && statusMessage.indexOf(successResp) != -1) {
            status = "SUCCESS";
         } else if (!"".equals(failureResp) && statusMessage.indexOf(failureResp) != -1) {
            status = rb.getString("ads.admin.server_settings.sms_settings.sending_failed_reason")
               + " : "
               + (statusMessage != null && !statusMessage.isEmpty() ? CommonUtil.encodeHTML(statusMessage) : statusMessage);
         } else {
            logger.log(Level.INFO, "CustomSMSProvider SMS : Response received " + statusMessage);
            if ("SUCCESS".equalsIgnoreCase(defaultResponse)) {
               status = !"".equals(successResp)
                  ? rb.getString("ads.admin.server_settings.sms_settings.sending_failed_reason") + " : " + CommonUtil.encodeHTML(statusMessage)
                  : defaultResponse;
            } else {
               status = rb.getString("ads.admin.server_settings.sms_settings.sms_sending_failed");
               logger.log(Level.INFO, "CustomSMSProvider SMS : SMS is Failed because of :  " + statusMessage);
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return status;
   }

   private String getMacro(String message, Hashtable prop) {
      String[] macros = new String[]{"message", "mobNo"};

      for (String macro : macros) {
         String key = "%" + macro + "%";
         String value = (String)prop.get(macro);
         message = message.replaceAll(key, StrUtil.escapeSplChars(value));
         String keyInSensitive = "(?i)" + key;
         message = message.replaceAll(keyInSensitive, StrUtil.escapeSplChars(value));
      }

      return message;
   }

   @Override
   public Boolean isMsgSent() {
      return true;
   }

   public void sendSMPPSMS(JSONObject accessParam) {
      OutputStreamWriter wr = null;
      BufferedReader rd = null;

      try {
         this.userName = accessParam.optString("CUSTOM_SMPP_USERNAME", null);
         this.password = accessParam.optString("CUSTOM_SMPP_PASSWORD", null);
         this.apiId = this.providerProps.getProperty("API_ID");
         int smppPort = accessParam.optInt("CUSTOM_SMPP_PORT");
         String smppHost = accessParam.optString("CUSTOM_SMPP_SERVER", null);
         this.sourceAddr = accessParam.optString("CUSTOM_SMPP_SOURCE_ADDRESS");
         this.systemType = accessParam.optString("CUSTOM_SMPP_ESME_SYSTEM_TYPE", "cp");
         this.smppTimeOut = accessParam.optInt("CUSTOM_SMPP_TIME_OUT", 5);
         this.esmeBindType = accessParam.optInt("CUSTOM_SMPP_ESME_BIND_TYPE", 2);
         this.sourceAddrTon = accessParam.optInt("CUSTOM_SMPP_SOURCE_ADDRESS_TON");
         this.sourceAddrNpi = accessParam.optInt("CUSTOM_SMPP_SOURCE_ADDRESS_NPI");
         this.destAddrTon = accessParam.optInt("CUSTOM_SMPP_DESTINATION_ADDRESS_TON");
         this.destAddrNpi = accessParam.optInt("CUSTOM_SMPP_DESTINATION_ADDRESS_NPI");
         String[] numbers = (String[])this.msgProps.get("NUMBERS");
         String number = StrUtil.getFormatedNumber(numbers[0], "SMPPCustomSMS");
         String message = this.msgProps.getProperty("MESSAGE");

         try {
            String sysId = this.connectAndBind(smppHost, smppPort);
            if (sysId != null) {
               String messageId = this.submitMessage(number, message.getBytes("UTF-16BE"));
               if (messageId != null) {
                  this.errorCode = "00000003";
               } else {
                  this.errorCode = "ads.admin.server_settings.sms_settings.custom.message_failed_smpp_submit_failed";
                  logger.log(Level.INFO, "CustomSMSProvider  SMS : ErrorCode in Sending SMS is " + this.errorCode);
               }

               this.unBind();
            } else {
               this.errorCode = "ads.admin.server_settings.sms_settings.custom.message_failed_smpp_bind_failed";
               logger.log(Level.INFO, "CustomSMSProvider  SMS : ErrorCode in Sending SMS is " + this.errorCode);
            }

            return;
         } catch (Exception var26) {
            logger.log(Level.INFO, "CustomSMSProvider  SMS : Exception while send SMS using SMPP is : " + var26);
            var26.printStackTrace();
            this.errorCode = var26.getMessage();
         }
      } catch (Exception var27) {
         var27.printStackTrace();
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Exception while Send SMS using SMPP :" + var27.getMessage());
         this.errorCode = "ads.admin.server_settings.sms_settings.message_failed";
         return;
      } finally {
         if (wr != null) {
            try {
               wr.close();
            } catch (Exception var25) {
               var25.printStackTrace();
            }
         }

         if (rd != null) {
            try {
               rd.close();
            } catch (Exception var24) {
               var24.printStackTrace();
            }
         }
      }
   }

   public String connectAndBind(String smppHost, int smppPort) throws Exception {
      String sysId = null;

      try {
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Connecting SMPP Socket Connection ");
         this.smppConnection = new Socket(smppHost, smppPort);
         logger.log(Level.INFO, "CustomSMSProvider  SMS : SMPP Connection Established for " + this.smppTimeOut + " seconds");
         this.in = new DataInputStream(new BufferedInputStream(this.smppConnection.getInputStream(), 65536));
         this.out = new DataOutputStream(this.smppConnection.getOutputStream());
         this.smppConnection.setSoTimeout(this.smppTimeOut * 1000);
         this.bindOrSubmitBytes = new byte[4];
         this.requestlength = 4;
         this.assignLength(this.requestlength);
         this.append(this.esmeBindType);
         this.append(0);
         this.append(this.sequenceNumber);
         this.sequenceNumber++;
         this.append(this.userName);
         this.append(this.password);
         this.append(this.esmeBindType);
         this.append((byte)52);
         this.append((byte)0);
         this.append((byte)0);
         this.append((byte)0);
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Going to Bind ");
         this.out.write(this.bindOrSubmitBytes);
         this.out.flush();
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Successfully Bind is submitted, Reading resonse ");
         sysId = this.processBindOrSubmitResponse();
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Finished Response, SystemId = " + sysId);
      } catch (UnknownHostException var5) {
         throw new Exception("ads.admin.server_settings.sms_settings.custom.message_failed_unknown_smpp_host");
      } catch (ConnectException var6) {
         throw new Exception("ads.admin.server_settings.sms_settings.custom.message_failed_cannot_connect_smpp");
      } catch (Exception var7) {
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Exception while Submitting Bind and Getting response: " + var7);
         var7.printStackTrace();
      }

      return sysId;
   }

   public String submitMessage(String number, byte[] message) {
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
         this.append((byte)8);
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

         logger.log(Level.INFO, "CustomSMSProvider  SMS : Going to Submit Message ");
         this.out.write(this.bindOrSubmitBytes);
         this.out.flush();
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Message is submitted,Reading response");
         messageId = this.processBindOrSubmitResponse();
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Finished response, MessageId = " + messageId);
      } catch (Exception var5) {
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Exception while Submitting MSG and Gettting response : " + var5);
      }

      return messageId;
   }

   public String processBindOrSubmitResponse() {
      String sysOrMsgId = null;

      try {
         int reponseLength = this.in.readInt();
         if (reponseLength < 16) {
            throw new Exception("ads.admin.server_settings.sms_settings.custom.message_failed_smpp_invalid_response");
         }

         int responseCommandId = this.in.readInt();
         int responseCommandStatus = this.in.readInt();
         int responseSequenceNumber = this.in.readInt();
         logger.log(
            Level.INFO,
            "CustomSMSProvider  SMS : reponseLength = "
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
            throw new Exception("ads.admin.server_settings.sms_settings.custom.message_failed_smpp_cant_read_response");
         }

         if (reponseLength > 16 && responseCommandStatus == 0) {
            sysOrMsgId = this.readCString(b);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Exception while send SMS using HTTP is : " + var14);
         var14.printStackTrace();
      }

      return sysOrMsgId;
   }

   public String readCString(byte[] bytes) {
      int i = 16;

      while (bytes[i] != 0) {
         i++;
      }

      int length = i - 16;
      return length == 0 ? null : new String(bytes, 16, length);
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
         logger.log(Level.INFO, "CustomSMSProvider  SMS : UnBinding Connection Starts");
         this.out.write(this.bindOrSubmitBytes);
         this.out.flush();
      } catch (Exception var10) {
         logger.log(Level.INFO, "CustomSMSProvider  SMS : Error in un binding SMPP connection");
      } finally {
         try {
            this.smppConnection.close();
         } catch (Exception var9) {
            logger.log(Level.INFO, "CustomSMSProvider  SMS : Error in closing socket  connection");
         }
      }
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

   public byte[] intToBytesArray(int data) {
      return new byte[]{(byte)((data & 0xFF000000) >> 24), (byte)((data & 0xFF0000) >> 16), (byte)((data & 0xFF00) >> 8), (byte)((data & 0xFF) >> 0)};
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
}
