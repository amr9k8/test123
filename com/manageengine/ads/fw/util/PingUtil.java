package com.manageengine.ads.fw.util;

import com.adventnet.util.NativePing;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class PingUtil {
   public static Logger logger = Logger.getLogger("ADSLogger");
   static final String DEFAULT_REPLY_FROM = "Reply from";
   static final String DEFAULT_BYTES = "bytes";
   static final String DEFAULT_WIN_RT = "Average";
   static final String DEFAULT_WIN_PL = "loss";
   static final String DEFAULT_UNIX_MATCHER = "64 bytes from";
   static final String DEFAULT_UNIX_RT = "time";
   static final String DEFAULT_UNIX_PL = "packet loss";
   protected static int count = 4;
   protected static int timeout = 0;
   protected static int retries = 0;
   protected static String packetSize = null;
   protected static String replyFrom;
   protected static String bytes;
   protected static String unix_matcher;
   public static Pattern windows_PacketLossPattern;
   public static Pattern windows_ResponseTimePattern;
   public static Pattern unix_PacketLossPattern;
   public static Pattern unix_ResponseTimePattern;
   private static String osname = System.getProperty("os.name");
   static boolean isWindows = osname.toLowerCase().startsWith("windows");
   static boolean isMAC = osname.toLowerCase().startsWith("mac");
   static String PING_CMD = "ping";
   static String PING_PARAMS = "\"-n\" 1";
   static boolean isSolaris = false;
   static int retriesCount = 0;
   public static boolean doNativePing;
   public static NativePing nPing;
   private static int codePage;
   private static String encoding = "UTF-8";

   private static void initPingParams() {
      boolean windows = System.getProperty("os.name").toLowerCase().startsWith("windows");
      if (windows) {
         setWinParams();
      } else {
         setUnixParams();
      }
   }

   private static void setWinParams() {
      replyFrom = "Reply from";
      bytes = "bytes";
      String responseTime = "Average";
      String packetLoss = "loss";
      windows_ResponseTimePattern = Pattern.compile(responseTime + "\\p{Punct}(\\d+)ms", 2);
      windows_PacketLossPattern = Pattern.compile("(\\d+)\\p{Punct}" + packetLoss, 2);
   }

   private static void setUnixParams() {
      unix_matcher = "64 bytes from";
      String responseTime = "time";
      String packetLoss = "packet";
      unix_PacketLossPattern = Pattern.compile("(\\d+)\\p{Punct}" + packetLoss, 2);
      if (System.getProperty("os.name").toLowerCase().startsWith("mac")) {
         unix_ResponseTimePattern = Pattern.compile(responseTime + "=(\\d+.?\\d+)(\\w+)", 2);
      } else {
         unix_ResponseTimePattern = Pattern.compile(responseTime + "\\p{Punct}(\\d+.?\\d+)(\\w+)" + unix_matcher.replaceAll("\\s+", ""), 2);
      }
   }

   private static Properties getExecPingPropsWithNP(String host, Properties pingProp) {
      int retries = Integer.parseInt(pingProp.getProperty("retries"));
      Properties toRet = new Properties();
      if (nPing == null) {
         nPing = new NativePing();
      }

      try {
         int result = nPing.pingHost(host, retries + 1, Integer.parseInt(pingProp.getProperty("timeOut")) * 1000, toRet);
         if (result == 0) {
            toRet.setProperty("result", String.valueOf(true));
         } else {
            toRet.setProperty("result", String.valueOf(false));
         }

         toRet.setProperty("command", "Native ICMP Check");
         return toRet;
      } catch (Exception var5) {
         nPing = null;
         return getExecPingProps(host, retries);
      }
   }

   public static Properties getPingResult(String host, Properties pingProp) {
      try {
         if (doNativePing) {
            return getExecPingPropsWithNP(host, pingProp);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return pingProp == null ? getExecPingProps(host, retriesCount) : getExecPingProps(host, pingProp);
   }

   public static Properties getExecPingProps(String host) {
      return getExecPingProps(host, retriesCount);
   }

   private static Properties getExecPingProps(String host, Properties pingProp) {
      String numberOfRequests = pingProp.getProperty("noOfRequests");
      int timeout = Integer.parseInt(pingProp.getProperty("timeOut"));
      String packetSize = pingProp.getProperty("packetSize");
      String cmd;
      String params;
      if (isWindows) {
         cmd = "ping";
         params = "\"-n\" " + numberOfRequests + " \"-w\" " + timeout * 1000L + " \"-l\" " + packetSize;
      } else if (isMAC) {
         cmd = "ping";
         params = "\"-c\" " + numberOfRequests + " \"-W\" " + timeout * Integer.parseInt(numberOfRequests) + " \"-s\" " + packetSize;
      } else {
         cmd = "/bin/ping";
         params = "\"-c\" " + numberOfRequests + " \"-w\" " + timeout * Integer.parseInt(numberOfRequests) + " \"-s\" " + packetSize;
      }

      params = params + " \"" + host + "\"";
      return executePingCmd(cmd, params, Integer.parseInt(pingProp.getProperty("retries")));
   }

   public static Properties getExecPingProps(String host, int retries) {
      String cmd;
      String params;
      if (isSolaris) {
         cmd = new String(PING_CMD);
         params = new String(PING_PARAMS + " \"" + host + "\" \"" + (retries + 1) + "\"");
      } else {
         cmd = new String(PING_CMD);
         params = new String(PING_PARAMS + " \"" + host + "\"");
      }

      return executePingCmd(cmd, params, retries);
   }

   private static Properties executePingCmd(String cmd, String params, int retries) {
      Properties prop = new Properties();
      boolean result = false;
      int retryCount = 0;

      do {
         ArrayList replyArr = ProcessUtil.executeAndGetOutput(false, cmd, params);
         StringBuilder reply = new StringBuilder();

         for (int i = 0; i < replyArr.size(); i++) {
            reply.append(replyArr.get(i).toString() + "\n");
         }

         prop.put("output", reply.toString());
         if (osname.startsWith("Windows")) {
            Pattern p = Pattern.compile(replyFrom + "(.*)" + bytes + "(.*)=(\\d)+", 8);
            if (p.matcher(reply).find()) {
               result = true;
            } else if (Pattern.compile(replyFrom + "(.*)", 8).matcher(reply).find()) {
               result = true;
            }
         } else if (osname.toLowerCase().startsWith("mac") || osname.startsWith("Linux") || osname.startsWith("FreeBSD")) {
            Pattern p = Pattern.compile(unix_matcher + "(.*)", 8);
            if (p.matcher(reply).find()) {
               result = true;
            }
         }
      } while (!isSolaris && !result && ++retryCount <= retries);

      prop.put("result", String.valueOf(result));
      prop.setProperty("command", cmd + " " + params);
      logger.log(Level.FINEST, "Ping result properties :: {0}", prop);
      return prop;
   }

   private static Properties getPingCommand() {
      if (isWindows) {
         return getPingCommandForWindows(count, timeout, packetSize);
      } else {
         return isMAC ? getPingCommandForMAC(count, timeout, packetSize) : getPingCommandForLinux(count, timeout, packetSize);
      }
   }

   private static Properties getPingCommandForWindows(int count, int timeout, String packetSizeStr) {
      Properties props = new Properties();
      props.setProperty("cmd", "ping");
      String params = "\"-n\" " + count;
      if (timeout > 0) {
         params = params + " \"-w\" " + timeout * 1000L;
      }

      if (packetSizeStr != null) {
         params = params + " \"-l\" " + packetSizeStr;
      }

      props.setProperty("params", params);
      return props;
   }

   private static Properties getPingCommandForLinux(int count, int timeout, String packetSizeStr) {
      Properties props = new Properties();
      props.setProperty("cmd", "ping");
      String params = " \"-c\" " + count + " \"-W\" ";
      if (timeout > 0) {
         timeout *= count;
      } else {
         timeout = count;
      }

      params = params + timeout;
      if (packetSizeStr != null) {
         params = params + " \"-s\" " + packetSizeStr;
      }

      props.setProperty("params", params);
      return props;
   }

   private static Properties getPingCommandForMAC(int count, int timeout, String packetSizeStr) {
      Properties props = new Properties();
      props.setProperty("cmd", "ping");
      String params = "\"-c\" " + count + " \"-W\" ";
      if (timeout > 0) {
         timeout *= count;
      } else {
         timeout = count;
      }

      params = params + timeout;
      if (packetSizeStr != null) {
         params = params + " \"-s\" " + packetSizeStr;
      }

      props.setProperty("params", params);
      return props;
   }

   private static boolean resetPingPattern() {
      if (isWindows) {
         replyFrom = "Reply from";
         bytes = "bytes";
         windows_ResponseTimePattern = Pattern.compile("Average".replaceAll("\\s+", "") + "\\p{Punct}(\\d+)ms", 2);
         windows_PacketLossPattern = Pattern.compile("(\\d+)\\p{Punct}" + "loss".replaceAll("\\s+", ""), 2);
         return true;
      } else {
         unix_matcher = "64 bytes from";
         unix_PacketLossPattern = Pattern.compile("(\\d+)\\p{Punct}" + "packet loss".replaceAll("\\s+", ""), 2);
         if (osname.toLowerCase().startsWith("mac")) {
            unix_ResponseTimePattern = Pattern.compile("time".replaceAll("\\s+", "") + "=(\\d+.?\\d+)(\\w+)", 2);
         } else {
            unix_ResponseTimePattern = Pattern.compile("time".replaceAll("\\s+", "") + "\\p{Punct}(\\d+.?\\d+)(\\w+)" + unix_matcher.replaceAll("\\s+", ""), 2);
         }

         return true;
      }
   }

   public static Properties traceRoute(String host, String maxhops, String timeout) {
      Properties toRet = new Properties();
      String command = getTraceCmd(host, maxhops);
      HashMap map = executeCommand(command.split(" "), timeout);
      toRet.setProperty("output", (String)map.get("result"));
      toRet.put("exitCode", (Integer)map.get("exitCode"));
      toRet.setProperty("command", command);
      return toRet;
   }

   private static String getTraceCmd(String hostInAction, String maxhops) {
      String TRACE_RT_CMD = "tracert";
      String cmd;
      if (osname.indexOf("Linux") != -1 || osname.indexOf("FreeBSD") != -1) {
         cmd = "traceroute -m " + maxhops + " " + hostInAction;
      } else if (osname.indexOf("Windows") != -1) {
         cmd = "tracert -h " + maxhops + " " + hostInAction;
      } else if (osname.indexOf("SunOS") != -1) {
         cmd = "/usr/sbin/traceroute -m " + maxhops + " " + hostInAction;
      } else if (isMAC) {
         cmd = "traceroute -m " + maxhops + " " + hostInAction;
      } else {
         cmd = new String(TRACE_RT_CMD + " " + hostInAction);
      }

      return cmd;
   }

   private static HashMap executeCommand(String[] cmd, String timeout) {
      int TIMEOUT = 60;
      StringBuffer sb = new StringBuffer();
      HashMap map = new HashMap();
      ProcessBuilder pb = new ProcessBuilder(cmd);
      pb.redirectErrorStream(true);
      Process process = null;
      InputStreamReader tst = null;

      try {
         if (timeout != null) {
            TIMEOUT = Integer.parseInt(timeout);
         }

         process = pb.start();
         Date d0 = new Date();
         tst = new InputStreamReader(process.getInputStream(), encoding);
         char c = (char)tst.read();
         if (c != -1) {
            sb.append(c);
         }

         while (c != -1) {
            if (!tst.ready()) {
               try {
                  process.exitValue();
                  map.put("exitCode", process.exitValue());
                  break;
               } catch (IllegalThreadStateException var28) {
                  try {
                     Thread.sleep(100L);
                  } catch (InterruptedException var27) {
                  }

                  Date d1 = new Date();
                  if (d1.getTime() > d0.getTime() + TIMEOUT * 1000) {
                     String command = "";

                     for (int i = 0; i < cmd.length; i++) {
                        command = command + cmd[i] + " ";
                     }

                     StringBuffer sb1 = new StringBuffer();
                     sb1.append("Timed out after ").append(TIMEOUT).append(" secs").append("\n").append(sb);
                     map.put("result", sb1.toString());
                     return map;
                  }
               }
            } else {
               c = (char)tst.read();
               sb.append(c);
            }
         }
      } catch (Exception var29) {
         if (process != null) {
            process.destroy();
         }
      } finally {
         try {
            if (tst != null) {
               tst.close();
            }
         } catch (IOException var26) {
         }
      }

      map.put("result", sb.toString());
      return map;
   }

   static {
      boolean reset = false;

      try {
         initPingParams();
         if (System.getProperty("os.name").toLowerCase().startsWith("windows")) {
            codePage = ADSNativeHandler.getConsoleCodePage();
            if (codePage == 932) {
               encoding = "Shift_JIS";
            }
         }
      } catch (Exception var4) {
         reset = true;
         resetPingPattern();
         var4.printStackTrace();
      }

      if (osname.startsWith("SunOS") || osname.startsWith("Solaris")) {
         PING_CMD = "/usr/sbin/ping";
         isSolaris = true;
      } else if (osname.startsWith("Linux")) {
         Properties props = getPingCommand();
         PING_CMD = props.getProperty("cmd");
         PING_PARAMS = props.getProperty("params");
      } else if (osname.startsWith("FreeBSD")) {
         Properties props = getPingCommand();
         PING_CMD = props.getProperty("cmd");
         PING_PARAMS = props.getProperty("params");
      } else if (!osname.toLowerCase().startsWith("windows") && !osname.toLowerCase().startsWith("mac")) {
         PING_CMD = "ping";
         PING_PARAMS = "\"-n\" 1";
      } else {
         Properties props = getPingCommand();
         PING_CMD = props.getProperty("cmd");
         PING_PARAMS = props.getProperty("params");
      }

      Properties outputProp = getExecPingProps("localhost");
      boolean doPing = isWindows
         ? Pattern.compile(replyFrom + "(.*)", 8).matcher(outputProp.getProperty("output")).find()
         : Boolean.valueOf(outputProp.getProperty("result"));
      if (!doPing && !reset) {
         String matcher = isWindows ? "Reply from" : "64 bytes from";
         doPing = Pattern.compile(matcher + "(.*)", 8).matcher(outputProp.getProperty("output")).find() ? resetPingPattern() : false;
      }

      doNativePing = !doPing;
   }
}
