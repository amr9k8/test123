package com.zoho.waf.old.util;

import com.zoho.waf.old.util.error.GeneralErrorCode;
import java.io.BufferedReader;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.SecureRandom;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CommonUtil {
   private static final int BUFFER_SIZE = 1024;
   private static final Logger LOGGER = Logger.getLogger(CommonUtil.class.getName());
   private static final int IPV4_MAX_OCTET_VALUE = 255;
   private static final String IPV4_REGEX = "^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$";
   static Pattern ipv4pattern = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");
   private static String resourcePath;
   public static SecureRandom secureRandom = null;

   public static boolean isValid(Object object) {
      return object != null && !"".equals(object);
   }

   public static boolean isJSONObjectFormat(String value) {
      return value.startsWith("{") && value.endsWith("}");
   }

   public static boolean isJSONArrayFormat(String value) {
      return value.startsWith("[") && value.endsWith("]");
   }

   public static InputStream getResourceAsStream(Class<?> cls, String resourceName) {
      InputStream inputStream = cls.getResourceAsStream(resourceName);
      if (inputStream != null) {
         LOGGER.log(Level.SEVERE, "Successfully located the resource  \"{0}\" from the class context", new Object[]{resourceName});
         return inputStream;
      } else {
         if (inputStream == null) {
            try {
               LOGGER.log(Level.SEVERE, " Failed to locate the resource \"{0}\" from class context", new Object[]{resourceName});
               String configFile = getResourceAsPath(cls.getName(), resourceName);
               inputStream = new FileInputStream(configFile);
               LOGGER.log(Level.SEVERE, "Successfully located the resource  \"{0}\" from the path \"{1}\"", new Object[]{resourceName, configFile});
            } catch (FileNotFoundException var4) {
               LOGGER.log(Level.SEVERE, " Exception occured while loading the  \"{0}\" file \"{1}\"", new Object[]{resourceName, var4.getMessage()});
               throw new IllegalStateException(GeneralErrorCode.ERROR_INTERNAL_CONFIG_FILE_NOT_LOADED.name());
            }
         }

         return inputStream;
      }
   }

   public static String getResourceAsPath(String className, String resourceName) {
      String configFile = getLibraryPath(className) + resourceName;
      if (!Files.exists(Paths.get(configFile))) {
         LOGGER.log(Level.SEVERE, " Failed to locate the resource \"{0}\" from the thread context and the file \"{1}\"", new Object[]{resourceName, configFile});
         configFile = getResourcePath() + File.separator + className.substring(0, className.lastIndexOf(46)).replace('.', '/') + File.separator + resourceName;
      }

      return configFile;
   }

   public static String getLibraryPath(String className) {
      String resourceName = className.replaceAll("\\.", "/") + ".class";
      String classLoaderPath = Thread.currentThread().getContextClassLoader().getResource(resourceName).getPath();
      if (classLoaderPath.indexOf("!") != -1) {
         classLoaderPath = classLoaderPath.substring(5, classLoaderPath.indexOf("!"));
      }

      String libPath = classLoaderPath.substring(0, classLoaderPath.lastIndexOf("/"));
      if (!libPath.endsWith(File.separator)) {
         libPath = libPath + File.separator;
      }

      return libPath;
   }

   private static String getResourcePath() {
      return resourcePath;
   }

   public static String convertInputStreamAsString(InputStream in) {
      int length = 0;
      StringBuilder content = new StringBuilder();
      char[] buffer = new char[1024];
      Reader reader = null;

      try {
         reader = new InputStreamReader(in);

         do {
            length = reader.read(buffer, 0, 1024);
            if (length > 0) {
               content.append(buffer, 0, length);
            }
         } while (length >= 0);
      } catch (IOException var9) {
         LOGGER.log(Level.SEVERE, "Exception occured while reading input stream -  {0}", var9.getMessage());
      } finally {
         safeClose(reader);
         safeClose(in);
      }

      return content.toString().trim();
   }

   public static void safeClose(Closeable closeableObject) {
      if (closeableObject != null) {
         try {
            closeableObject.close();
         } catch (IOException var2) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while try to close the object : {0}, Exception Message : {1}",
               new Object[]{closeableObject.getClass().getName(), var2.getMessage()}
            );
         }
      }
   }

   public static int getSecureRandomNumber() {
      return secureRandom != null ? secureRandom.nextInt(50) : 0;
   }

   public static String convertFileToString(File file) throws IOException {
      int length = 0;
      StringBuilder content = new StringBuilder();
      char[] buffer = new char[1024];
      BufferedReader reader = null;

      try {
         reader = new BufferedReader(new FileReader(file));

         while ((length = reader.read(buffer)) != -1) {
            content.append(String.valueOf(buffer, 0, length));
         }
      } catch (IOException var13) {
         LOGGER.log(Level.SEVERE, "Exception occured while reading File -  {0}", var13.getMessage());
         throw var13;
      } finally {
         try {
            reader.close();
         } catch (IOException var12) {
            LOGGER.log(Level.SEVERE, "Unable to close Buffer reader");
            throw var12;
         }
      }

      return content.toString().trim();
   }

   public static String getRandomFileName(String fileprefix) {
      return fileprefix + System.currentTimeMillis() + getSecureRandomNumber();
   }

   public static String toRuleString(Range range) {
      return range.getLowerLimit() + (range.getRelationalOperator() != null ? range.getRelationalOperator() : "-") + range.getUpperLimit();
   }

   public static boolean isValidInet4Address(String inet4Address) {
      String[] groups = match(inet4Address);
      if (groups == null) {
         return false;
      } else {
         for (String ipSegment : groups) {
            if (ipSegment == null || ipSegment.length() == 0) {
               return false;
            }

            int iIpSegment = 0;

            try {
               iIpSegment = Integer.parseInt(ipSegment);
            } catch (NumberFormatException var8) {
               return false;
            }

            if (iIpSegment > 255) {
               return false;
            }

            if (ipSegment.length() > 1 && ipSegment.startsWith("0")) {
               return false;
            }
         }

         return true;
      }
   }

   public static String[] match(String value) {
      if (value == null) {
         return null;
      } else {
         Matcher matcher = ipv4pattern.matcher(value);
         if (!matcher.matches()) {
            return null;
         } else {
            int count = matcher.groupCount();
            String[] groups = new String[count];

            for (int j = 0; j < count; j++) {
               groups[j] = matcher.group(j + 1);
            }

            return groups;
         }
      }
   }

   public boolean isValidDate(String value, List<String> datePattern) {
      if (value != null && datePattern != null && !datePattern.isEmpty()) {
         Iterator var3 = datePattern.iterator();
         if (var3.hasNext()) {
            String format = (String)var3.next();
            SimpleDateFormat formatter = new SimpleDateFormat(format);
            formatter.setLenient(false);

            try {
               formatter.parse(value);
               return true;
            } catch (ParseException var7) {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static String convertListToString(List<String> list) {
      StringBuilder sb = new StringBuilder();

      for (String str : list) {
         sb.append(str).append(",");
      }

      return sb.length() > 0 ? sb.substring(0, sb.length() - 1) : list.toString();
   }

   public static boolean contains(List<String> list, List<String> tobeChecked) {
      for (String value : tobeChecked) {
         if (list.contains(value)) {
            return true;
         }
      }

      return false;
   }

   public static File convertStringToFile(File file, String content) {
      FileOutputStream fos = null;

      try {
         fos = new FileOutputStream(file);
         fos.write(content.getBytes());
      } catch (IOException var7) {
         LOGGER.log(Level.SEVERE, "Exception occured while writing into File -  {0}, Exception : {1}", new Object[]{file.getPath(), var7.getMessage()});
      } finally {
         safeClose(fos);
      }

      return file;
   }

   static {
      try {
         secureRandom = SecureRandom.getInstance("SHA1PRNG", "SUN");
      } catch (NoSuchProviderException | NoSuchAlgorithmException var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while creating securerandom instance , exception  : ", (Throwable)var1);
      }
   }
}
