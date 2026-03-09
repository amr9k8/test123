package com.zoho.waf.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.InitialDirContext;

public class CommonUtil {
   private static final Logger LOGGER = Logger.getLogger(CommonUtil.class.getName());

   public static boolean isValid(Object value) {
      return value != null && !"".equals(value);
   }

   public static String getServerHome() {
      return System.getProperty("AS.SERVER.DIR");
   }

   public static String getCurrentAppServerIP() {
      try {
         return InetAddress.getLocalHost().getHostAddress();
      } catch (UnknownHostException var1) {
         LOGGER.log(Level.SEVERE, "Exception occured while getting the current AppServer IP value. Exception : {0}", var1.getMessage());
         return null;
      }
   }

   public static void createZip(String zipFolder, String sourceFolder) throws Exception {
      File sourceFile = new File(sourceFolder);
      URI base = sourceFile.toURI();
      List<File> directoryList = new ArrayList<>();
      directoryList.add(sourceFile);
      FileOutputStream fos = null;
      ZipOutputStream zos = null;
      byte[] buffer = new byte[1024];

      try {
         fos = new FileOutputStream(zipFolder);
         zos = new ZipOutputStream(fos);

         for (int i = 0; i < directoryList.size(); i++) {
            sourceFile = directoryList.get(i);

            for (File file : sourceFile.listFiles()) {
               String fileName = base.relativize(file.toURI()).getPath();
               if (file.isDirectory()) {
                  directoryList.add(file);
                  fileName = fileName.endsWith("/") ? fileName : fileName + "/";
                  zos.putNextEntry(new ZipEntry(fileName));
               } else {
                  zos.putNextEntry(new ZipEntry(fileName));
                  FileInputStream in = null;

                  try {
                     in = new FileInputStream(file);

                     int bufferRead;
                     while ((bufferRead = in.read(buffer)) > 0) {
                        zos.write(buffer, 0, bufferRead);
                     }
                  } finally {
                     if (in != null) {
                        in.close();
                     }

                     if (zos != null) {
                        zos.closeEntry();
                     }
                  }
               }
            }
         }
      } catch (Exception var25) {
         LOGGER.log(Level.SEVERE, "Exception while zip the files", (Throwable)var25);
         throw var25;
      } finally {
         if (zos != null) {
            zos.close();
         }

         if (fos != null) {
            fos.close();
         }
      }
   }

   public static boolean isCNAMEPointedToZohoDomains(Pattern trusteddomainPattern, Pattern zohodomainPattern, List<String> cnameDoamins) {
      try {
         for (String cname : cnameDoamins) {
            if (trusteddomainPattern != null && trusteddomainPattern.matcher(cname).matches()) {
               return true;
            }

            if (zohodomainPattern != null && zohodomainPattern.matcher(cname).matches()) {
               return true;
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, "Exception while checking CName mapping for domain : {0}, Exception : {1}", new Object[]{cnameDoamins, var5});
      }

      return false;
   }

   public static List<String> getCNAMEDomains(String serviceDomain, ArrayList<String> arrayList) {
      try {
         Properties env = new Properties();
         env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
         InitialDirContext idc = new InitialDirContext(env);
         Attributes attrs = idc.getAttributes(serviceDomain, new String[]{"CNAME"});
         Attribute attr = attrs.get("CNAME");
         if (attr != null) {
            String cnameDomain = String.valueOf(attr.get());
            String originCheck = serviceDomain + ".";
            arrayList.add(cnameDomain);
            if (!cnameDomain.equals(originCheck)) {
               return getCNAMEDomains(cnameDomain, arrayList);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.FINE, "Exception while checking CName mapping for domain : {0}, Exception : {1}", new Object[]{serviceDomain, var8});
      }

      return arrayList;
   }

   public static boolean isTrustedDomain(String domain, Pattern trusteddomainPattern) {
      try {
         if (trusteddomainPattern != null && trusteddomainPattern.matcher(domain).matches()) {
            return true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.WARNING, "Exception while checking trusted domain : {0}, Exception : {1}", new Object[]{domain, var3});
      }

      return false;
   }

   public static int getNumOfProcessors() {
      return Runtime.getRuntime().availableProcessors();
   }

   public static long getProcessID() {
      try {
         String name = ManagementFactory.getRuntimeMXBean().getName();
         int indexOf = name.indexOf("@");
         String pidStr = name.substring(0, indexOf);
         return Long.parseLong(pidStr);
      } catch (Exception var3) {
         return -1L;
      }
   }

   public static <K, V extends Comparable<? super V>> List<Entry<K, V>> mapSortByValues(Map<K, V> map) {
      List<Entry<K, V>> sortedEntries = new ArrayList<>(map.entrySet());
      Collections.sort(sortedEntries, (e1, e2) -> {
         return e2.getValue().compareTo(e1.getValue());
      });
      return sortedEntries;
   }
}
