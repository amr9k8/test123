package com.adventnet.persistence.fos;

import com.adventnet.db.api.RelationalAPI;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/** @deprecated */
public class FOSUtil {
   private static final Logger LOG = Logger.getLogger(FOSUtil.class.getName());

   public static String getIPAddr(String publicIP) {
      String ipaddr = null;

      try {
         Enumeration<NetworkInterface> n = NetworkInterface.getNetworkInterfaces();

         while (n.hasMoreElements()) {
            NetworkInterface e = n.nextElement();
            Enumeration<InetAddress> a = e.getInetAddresses();

            while (a.hasMoreElements()) {
               InetAddress addr = a.nextElement();
               if (!addr.isLoopbackAddress() && addr instanceof Inet4Address && !addr.getHostAddress().equals(publicIP)) {
                  ipaddr = addr.getHostAddress();
               }
            }
         }

         return ipaddr;
      } catch (Exception var6) {
         LOG.log(Level.SEVERE, var6.getMessage());
         throw new RuntimeException("Error in obtaining IP address", var6);
      }
   }

   public static List<String> getList(String prefix, String prop) {
      if (prop == null) {
         throw new IllegalArgumentException("Property to be splitted cannot be null");
      } else {
         List<String> list = new ArrayList<>();
         String[] parts = prop.split(",");

         for (String entry : parts) {
            if (entry.trim().length() > 0) {
               list.add((prefix + entry).trim());
            }
         }

         return list;
      }
   }

   public static String getValue(Properties props, String property) {
      String val = props.getProperty(property);
      if (val == null) {
         throw new IllegalArgumentException("The Mandatory property " + property + " is not configured or null");
      } else {
         return val;
      }
   }

   public static Map<Integer, String> getIndexVsDirMap(String prop) throws FOSException {
      Map<Integer, String> map = new HashMap<>();

      try {
         if (prop.trim().length() != 0) {
            String[] parts_outer = prop.split(",");

            for (String entry : parts_outer) {
               if (entry.trim().length() > 2) {
                  String[] parts_inner = entry.split(":");
                  if (parts_inner.length > 1) {
                     map.put(Integer.parseInt(parts_inner[0].trim()), parts_inner[1].trim());
                  }
               }
            }
         }

         return map;
      } catch (Exception var8) {
         var8.printStackTrace();
         throw new FOSException(FOSErrorCode.ERROR_MISC, "Error in getting property " + prop + ". Excepted format 1:prop,2:prop,3:prop");
      }
   }

   public static Map<Integer, List<String>> getIndexVsExcludeDirMap(String prefix, Map<Integer, String> dirMap, String prop) throws FOSException {
      Map<Integer, List<String>> map = new HashMap<>();

      try {
         if (prop.trim().length() != 0) {
            String[] parts_outer = prop.split(";");

            for (String entry : parts_outer) {
               if (entry.trim().length() > 2) {
                  String[] parts_inner = entry.split(":");
                  if (parts_inner.length > 1) {
                     Integer index = Integer.parseInt(parts_inner[0].trim());
                     map.put(index, getList(prefix + dirMap.get(index) + "\\", parts_inner[1]));
                  }
               }
            }
         }

         return map;
      } catch (Exception var11) {
         var11.printStackTrace();
         throw new FOSException(FOSErrorCode.ERROR_MISC, "Error in getting property " + prop + ". Excepted format 1:prop,prop; 2:prop; 3:prop,prop");
      }
   }

   public static boolean checkNetUseCommand(String machineName, String shareName, String userName, String password) {
      List<String> commandList = new ArrayList<>();

      boolean t;
      try {
         LOG.log(Level.INFO, "checking net use command");
         commandList.add("cmd");
         commandList.add("/c");
         commandList.add("net");
         commandList.add("use");
         commandList.add("\\\\" + machineName + "\\" + shareName);
         commandList.add("/user:" + userName);
         commandList.add(password);
         if (!validateCredential(userName) && !validateCredential(machineName) && !validateCredential(shareName)) {
            throw new FOSException(FOSErrorCode.INVALID_CHARACTER_IN_CREDENTIAL, "userName or machine name or share name has invalid characters");
         }

         if (executeCommand(commandList, LOG) != 0) {
            throw new Exception("NET USE command execution failed");
         }

         LOG.log(Level.INFO, "net use command execution is successful");
         t = true;
      } catch (Throwable var10) {
         LOG.log(Level.SEVERE, "Exception occurred while checking net use command :: ", var10);
         return false;
      } finally {
         LOG.log(Level.INFO, "Deleting net use login");
         commandList = new ArrayList<>();
         commandList.add("cmd");
         commandList.add("/c");
         commandList.add("net");
         commandList.add("use");
         commandList.add("\\\\" + machineName + "\\" + shareName);
         commandList.add("/d");
         executeCommand(commandList, LOG);
      }

      return t;
   }

   public static int executeCommand(List<String> cmds, Logger out) {
      Process process = null;

      int exitValue;
      try {
         ProcessBuilder pb = new ProcessBuilder(cmds);
         process = pb.start();
         RelationalAPI.getInstance().getDBAdapter().getDBInitializer().dump(process, out);
         out.log(Level.INFO, "Process waitFor Returns :: [{0}]", process.waitFor());
         exitValue = process.exitValue();
         out.log(Level.INFO, "Process exit value :: [{0}]", exitValue);
         return exitValue;
      } catch (Exception var9) {
         LOG.log(Level.SEVERE, "exception occurred while executing command :: ", (Throwable)var9);
         exitValue = -1;
      } finally {
         if (process != null) {
            process.destroy();
         }
      }

      return exitValue;
   }

   public static String sanitizeCredential(String credential) {
      if (credential.contains("\"")) {
         credential = credential.replace("\"", "\"\"");
      }

      return credential;
   }

   public static boolean validateCredential(String credential) {
      return !credential.contains("\"");
   }
}
