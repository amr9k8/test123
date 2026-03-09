package com.manageengine.ads.fw.sms;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SMPPSMSProvider implements SMSProvider {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private Properties providerProps = null;
   private Properties msgProps = null;
   private String deliveryStatus = null;
   private String errorCode = null;
   private String systemId = null;
   private String password = null;
   private String apiId = null;
   private String providerName = null;
   private Socket smppConnection;
   private DataInputStream in;
   private DataOutputStream out;
   private byte[] bindOrSubmitBytes;
   public int sequenceNumber = 1;
   private int requestlength;
   private String sourceAddr = "";
   private int sourceAddrTon = 0;
   private int sourceAddrNpi = 0;
   private int destAddrTon = 0;
   private int destAddrNpi = 0;

   @Override
   public void setSMSProperties(Properties providerProps, Properties msgProps) {
      try {
         logger.log(Level.INFO, "HTTPSMSProvider : SetSMSProperties");
         this.providerProps = providerProps;
         this.msgProps = msgProps;
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }
   }

   @Override
   public void sendSMS() {
      OutputStreamWriter wr = null;
      BufferedReader rd = null;

      try {
         this.systemId = this.providerProps.getProperty("USER_NAME");
         this.password = this.providerProps.getProperty("PASSWORD");
         this.apiId = this.providerProps.getProperty("API_ID");
         JSONObject accessParam = new JSONObject(this.providerProps.getProperty("ACCESS_PARAM"));
         this.providerName = accessParam.optString("PROVIDER_NAME");
         int smppPort = accessParam.optInt("PORT_NO");
         String smppHost = accessParam.optString("SERVER_NAME", null);
         this.sourceAddr = accessParam.optString("SOURCE_ADDRESS");
         this.sourceAddrTon = accessParam.optInt("SOURCE_TON");
         this.sourceAddrNpi = accessParam.optInt("SOURCE_NPI");
         this.destAddrTon = accessParam.optInt("DESIGN_TON");
         this.destAddrNpi = accessParam.optInt("DESIGN_NPI");
         String[] numbers = (String[])this.msgProps.get("NUMBERS");
         String number = this.getFormatedNumber(numbers[0], accessParam.optString("NUMBER_FORMAT", null));
         String message = this.msgProps.getProperty("MESSAGE");

         try {
            String sysId = this.connectAndBind(smppHost, smppPort);
            if (sysId != null) {
               String messageId = this.submitMessage(number, message.getBytes("UTF-16BE"));
               if (messageId != null) {
                  if (this.errorCode == null) {
                     this.errorCode = "00000003";
                  }
               } else {
                  this.errorCode = "Submitting SMS failed ";
                  logger.log(Level.INFO, this.providerName + " SMS : ErrorCode in Sending SMS is " + this.errorCode);
               }

               this.unBind();
            } else {
               this.errorCode = "Binding failed with the SMSC";
               logger.log(Level.INFO, this.providerName + " SMS : ErrorCode in Sending SMS is " + this.errorCode);
            }

            return;
         } catch (Exception var26) {
            logger.log(Level.INFO, this.providerName + " SMS : Exception while send SMS using HTTP is : " + var26);
            this.errorCode = var26.toString();
         }
      } catch (Exception var27) {
         logger.log(Level.INFO, this.providerName + " SMS : Exception while Send SMS using URL");
         this.errorCode = "Unexpected Error Occurred. Try again later.";
         return;
      } finally {
         if (wr != null) {
            try {
               wr.close();
            } catch (Exception var25) {
               logger.log(Level.INFO, "", (Throwable)var25);
            }
         }

         if (rd != null) {
            try {
               rd.close();
            } catch (Exception var24) {
               logger.log(Level.INFO, "", (Throwable)var24);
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
         logger.log(Level.INFO, this.providerName + " SMS : UnBinding Connection Starts");
         this.out.write(this.bindOrSubmitBytes);
         this.out.flush();
      } catch (Exception var10) {
         logger.log(Level.INFO, this.providerName + " SMS : Error in un binding SMPP connection");
      } finally {
         try {
            this.smppConnection.close();
         } catch (Exception var9) {
            logger.log(Level.INFO, this.providerName + " SMS : Error in closing socket  connection");
         }
      }
   }

   public String processBindOrSubmitResponse() {
      String sysOrMsgId = null;

      try {
         int reponseLength = this.in.readInt();
         if (reponseLength < 16) {
            throw new Exception("response Length should not less than 16 Byte");
         }

         int responseCommandId = this.in.readInt();
         int responseCommandStatus = this.in.readInt();
         int responseSequenceNumber = this.in.readInt();
         logger.log(
            Level.INFO,
            this.providerName
               + " SMS : reponseLength = "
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
            throw new Exception("Cannot read the mentioned legth from the buffer");
         }

         if (reponseLength > 16 && responseCommandStatus == 0) {
            sysOrMsgId = this.readCString(b);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, this.providerName + " SMS : Exception while send SMS using HTTP is : " + var14);
      }

      return sysOrMsgId;
   }

   public String connectAndBind(String smppHost, int smppPort) {
      String sysId = null;

      try {
         logger.log(Level.INFO, this.providerName + " SMS : Connecting SMPP Socket Connection ");
         this.smppConnection = new Socket(smppHost, smppPort);
         logger.log(Level.INFO, this.providerName + " SMS : SMPP Connection Established ");
         this.in = new DataInputStream(new BufferedInputStream(this.smppConnection.getInputStream(), 65536));
         this.out = new DataOutputStream(this.smppConnection.getOutputStream());
         this.smppConnection.setSoTimeout(5050);
         this.bindOrSubmitBytes = new byte[4];
         this.requestlength = 4;
         this.assignLength(this.requestlength);
         this.append(2);
         this.append(0);
         this.append(this.sequenceNumber);
         this.sequenceNumber++;
         this.append(this.systemId);
         this.append(this.password);
         this.append("cp");
         this.append(52);
         this.append(0);
         this.append(0);
         this.append(0);
         logger.log(Level.INFO, this.providerName + " SMS : Going to Bind ");
         this.out.write(this.bindOrSubmitBytes);
         this.out.flush();
         logger.log(Level.INFO, this.providerName + " SMS : Successfully Bind is submitted, Reading resonse ");
         sysId = this.processBindOrSubmitResponse();
         logger.log(Level.INFO, this.providerName + " SMS : Finished Response, SystemId = " + sysId);
      } catch (Exception var5) {
         logger.log(Level.INFO, this.providerName + " SMS : Exception while Submitting Bind and Getting response: " + var5);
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
         this.append((byte)message.length);
         this.append(message);
         logger.log(Level.INFO, this.providerName + " SMS : Going to Submit Message ");
         this.out.write(this.bindOrSubmitBytes);
         this.out.flush();
         logger.log(Level.INFO, this.providerName + " SMS : Message is submitted,Reading response");
         messageId = this.processBindOrSubmitResponse();
         logger.log(Level.INFO, this.providerName + " SMS : Finished response, MessageId = " + messageId);
      } catch (Exception var5) {
         logger.log(Level.INFO, this.providerName + " SMS : Exception while Submitting MSG and Gettting response : " + var5);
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

   @Override
   public String getDeliveryStatus() {
      if (this.errorCode.equals("00000003")) {
         this.deliveryStatus = "ads.common.text.smssent";
      } else {
         this.deliveryStatus = this.errorCode != null ? this.errorCode : "Unexpected Error Occurred. Try again later.";
      }

      return this.deliveryStatus;
   }

   public String getFormatedNumber(String mobileNo, String formatType) {
      if ("Numbers".equalsIgnoreCase(formatType)) {
         return mobileNo.replaceAll("[^0-9]+", "");
      } else {
         return "NumbersPlus".equalsIgnoreCase(formatType) ? mobileNo.replaceAll("[^+0-9]+", "") : mobileNo;
      }
   }

   @Override
   public Boolean isMsgSent() {
      return true;
   }
}
