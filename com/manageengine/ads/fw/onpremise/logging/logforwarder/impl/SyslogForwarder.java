package com.manageengine.ads.fw.onpremise.logging.logforwarder.impl;

import com.manageengine.ads.fw.onpremise.logging.logforwarder.LogForwardInterface;
import java.io.DataOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.TimeZone;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SyslogForwarder implements LogForwardInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");
   Socket tcpClientSocket = null;
   public DatagramSocket udpSocket = null;
   String connectedServer = null;
   public DataOutputStream tcpOPStream = null;
   private static DatagramPacket packet = new DatagramPacket(new byte[0], 0);
   public InetAddress ipAddress = null;
   String hostName;
   static String productName;

   public void initSockets(String type, HashMap config) {
      try {
         if (this.ipAddress == null) {
            this.ipAddress = InetAddress.getByName((String)config.get("HOST"));
         }

         String hostname = this.ipAddress.getHostName();
         String stringPort = (String)config.get("PORT");
         int port = Integer.parseInt(stringPort);
         if (type.equalsIgnoreCase("tcp")) {
            if (this.tcpClientSocket == null || this.tcpClientSocket.isClosed()) {
               this.tcpClientSocket = new Socket(hostname, port);
               this.connectedServer = hostname + port;
               if (this.tcpOPStream == null) {
                  this.tcpOPStream = new DataOutputStream(this.tcpClientSocket.getOutputStream());
               }
            }
         } else if (type.equalsIgnoreCase("udp") && (this.udpSocket == null || this.udpSocket.isClosed())) {
            this.udpSocket = new DatagramSocket();
            this.connectedServer = hostname + port;
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "SyslogForwarder.initSockets", (Throwable)var6);
      }
   }

   @Override
   public boolean sendMessage(HashMap msg, HashMap config) {
      String message = this.formatMessage(msg, config);
      return this.makeAndSendMessage(message, config);
   }

   @Override
   public boolean sendMessage(HashMap msg, HashMap config, Long time) {
      String message = this.formatMessage(msg, config, time);
      return this.makeAndSendMessage(message, config);
   }

   @Override
   public String formatMessage(HashMap msg, HashMap config) {
      String version = (String)config.get("version");
      String dateFormatPattern = version.equals("5424") ? "yyyy-MM-dd'T'HH:mm:ss.SSSXXX" : "MMM dd HH:mm:ss";
      SimpleDateFormat sdfDate = new SimpleDateFormat(dateFormatPattern);
      if (config.containsKey("TIMEZONE") && config.get("TIMEZONE") != null) {
         sdfDate.setTimeZone((TimeZone)config.get("TIMEZONE"));
      }

      Calendar cal = new GregorianCalendar();
      String time = sdfDate.format(cal.getTime());
      String message;
      if (version.equalsIgnoreCase("rawlog")) {
         message = this.formatMessageToRaw(msg, config, time);
      } else if (version.equalsIgnoreCase("cef")) {
         message = this.formatMessageToCEF(msg, config, time);
      } else {
         message = this.formatMessageToStandard(msg, config, time);
      }

      return message;
   }

   @Override
   public String formatMessage(HashMap msg, HashMap config, Long time) {
      String version = (String)config.get("version");
      String dateFormatPattern = version.equals("5424") ? "yyyy-MM-dd'T'HH:mm:ss.SSSXXX" : "MMM dd HH:mm:ss";
      SimpleDateFormat sdfDate = new SimpleDateFormat(dateFormatPattern);
      if (config.containsKey("TIMEZONE") && config.get("TIMEZONE") != null) {
         sdfDate.setTimeZone((TimeZone)config.get("TIMEZONE"));
      }

      String timeString = sdfDate.format(time);
      String message;
      if (version.equalsIgnoreCase("rawlog")) {
         message = this.formatMessageToRaw(msg, config, timeString);
      } else if (version.equalsIgnoreCase("cef")) {
         message = this.formatMessageToCEF(msg, config, timeString);
      } else {
         message = this.formatMessageToStandard(msg, config, timeString);
      }

      return message;
   }

   private boolean makeAndSendMessage(String message, HashMap config) {
      boolean retval = true;

      try {
         String protocol = (String)config.get("protocol");
         if (protocol.equalsIgnoreCase("tcp")) {
            retval = this.tcpSend(message, config);
         } else if (protocol.equalsIgnoreCase("udp")) {
            retval = this.udpSend(message, config);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "SyslogForwarder.sendMessage", (Throwable)var5);
         retval = false;
      }

      return retval;
   }

   public boolean udpSend(String message, HashMap config) throws UnknownHostException {
      try {
         this.initSockets("udp", config);
         int port = Integer.parseInt((String)config.get("PORT"));
         byte[] sendData = message.getBytes();
         packet.setData(sendData);
         packet.setLength(packet.getData().length);
         packet.setAddress(this.ipAddress);
         packet.setPort(port);
         this.udpSocket.send(packet);
         return true;
      } catch (Exception var5) {
         logger.log(Level.INFO, "SyslogForwarder.sendMessage", (Throwable)var5);
         return false;
      }
   }

   public boolean tcpSend(String message, HashMap config) throws UnknownHostException {
      try {
         this.initSockets("tcp", config);

         try {
            this.tcpOPStream.writeBytes(message + "\n");
         } catch (SocketException var4) {
            if (Boolean.parseBoolean((String)config.get("LOGFORWARDER_WAIT_ON_SOCKET_ERROR"))) {
               Thread.sleep(1000L);
            }

            this.tcpOPStream = null;
            this.tcpClientSocket.close();
            this.initSockets("tcp", config);
            this.tcpOPStream.writeBytes(message + "\n");
         }

         return true;
      } catch (Exception var5) {
         logger.log(Level.INFO, "SyslogForwarder.sendMessage", (Throwable)var5);
         return false;
      }
   }

   private String formatMessageToStandard(HashMap<String, String> msg, HashMap config, String time) {
      String retString = "";

      try {
         String version = (String)config.get("version");
         retString = retString + "<" + config.get("severity") + ">";
         if (version.equals("5424")) {
            retString = retString + "1 ";
         }

         retString = retString + time;
         if (this.hostName == null) {
            try {
               this.hostName = InetAddress.getLocalHost().getHostName();
            } catch (Exception var8) {
               this.hostName = "Unknown Host";
            }
         }

         if (version.equals("5424")) {
            retString = retString + " " + this.hostName + " " + config.get("PRODUCT_NAME") + " - - - ";
         } else {
            retString = retString + " " + this.hostName + " " + config.get("PRODUCT_NAME") + ": ";
         }

         retString = retString + (String)config.get("hostNameSeparator");

         for (Entry<String, String> map : msg.entrySet()) {
            retString = retString + config.get("keyPrefix") + map.getKey() + config.get("keyValueSeparator") + map.getValue() + config.get("valueSuffix");
         }

         return retString + "\n";
      } catch (Exception var9) {
         logger.log(Level.INFO, "SyslogForwarder.formatMessageToStandard", (Throwable)var9);
         return null;
      }
   }

   private String formatMessageToRaw(HashMap<String, String> msg, HashMap config, String time) {
      String retString = "";

      try {
         StringBuilder messageBuilder = new StringBuilder();
         messageBuilder.append("{\"host\":\"");
         if (this.hostName == null) {
            try {
               this.hostName = InetAddress.getLocalHost().getHostName();
            } catch (Exception var10) {
               this.hostName = "Unknown Host";
            }
         }

         StringBuilder builder = new StringBuilder();
         builder.append("{");

         for (Entry<String, String> it : msg.entrySet()) {
            String key = it.getKey();
            builder.append("\"" + key + "\":\"" + msg.get(key) + "\",");
         }

         builder.append("}");
         messageBuilder.append(this.hostName);
         messageBuilder.append("\",\"productName\":\"");
         messageBuilder.append(config.get("PRODUCT_NAME"));
         messageBuilder.append("\",\"message\":\"");
         messageBuilder.append((CharSequence)builder);
         messageBuilder.append("\",\"time\":\"");
         messageBuilder.append(time);
         messageBuilder.append("\"}");
         messageBuilder.append("\n");
         retString = messageBuilder.toString();
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "SyslogForwarder.formatMessageToRaw", (Throwable)var11);
      }

      return retString;
   }

   private String formatMessageToCEF(HashMap<String, String> msg, HashMap config, String time) {
      String retString = "";

      try {
         String cefSeparator = "|";
         String singleSpace = " ";
         time = reformatDate("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "MMM dd yyyy HH:mm:ss.SSS zzz", time);
         retString = retString + time;
         if (this.hostName == null) {
            try {
               this.hostName = InetAddress.getLocalHost().getHostName();
            } catch (Exception var10) {
               this.hostName = "Unknown Host";
            }
         }

         retString = retString + " " + this.hostName;
         retString = retString + " " + config.get("cefVersion");
         retString = retString + "|" + config.get("cefDeviceVendor");
         retString = retString + "|" + config.get("PRODUCT_NAME");
         retString = retString + "|" + config.get("cefDeviceVersion");
         retString = retString + "|" + config.get("cefDeviceEventClassId");
         retString = retString + "|" + config.get("cefEventDescription");
         retString = retString + "|" + config.get("cefSeverity");
         retString = retString + "|dvchost=" + this.hostName;
         retString = retString + " dvc=" + InetAddress.getLocalHost().getHostAddress();
         retString = retString + " dtz=" + TimeZone.getDefault().getDisplayName();
         String msgVal = "";

         for (Entry<String, String> obj : msg.entrySet()) {
            msgVal = msgVal + config.get("keyPrefix") + obj.getKey() + config.get("keyValueSeparator") + obj.getValue() + config.get("valueSuffix");
         }

         msgVal = msgVal.replaceAll("=", "\\\\=");
         retString = retString + " msg=" + msgVal + "\n";
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "SyslogForwarder.formatMessageToCEF", (Throwable)var11);
      }

      return retString;
   }

   private static String reformatDate(String oldFormat, String newFormat, String date) {
      SimpleDateFormat oldSdf = new SimpleDateFormat(oldFormat);
      SimpleDateFormat newSdf = new SimpleDateFormat(newFormat);

      try {
         return newSdf.format(oldSdf.parse(date));
      } catch (Exception var6) {
         return date;
      }
   }
}
