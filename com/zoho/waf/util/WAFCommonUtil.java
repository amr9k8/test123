package com.zoho.waf.util;

import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.util.error.GeneralErrorCode;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.SecureRandom;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class WAFCommonUtil {
   public static final int BUFFER_SIZE = 1024;
   private static final Logger LOGGER = Logger.getLogger(WAFCommonUtil.class.getName());
   public static final long ONE_MB = 1048576L;
   private static final int IPV4_MAX_OCTET_VALUE = 255;
   private static final String IPV4_REGEX = "^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$";
   static Pattern ipv4pattern = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");
   private static final String WAF_SCHEDULER_THREAD_NAME = "wafng_scheduler";
   private static final ScheduledExecutorService WAF_SCHEDULER;
   public static final char[] HEX = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
   public static final String USERAGENT_PARSER_FILE_PATH = "regexes.yaml";
   private static String resourcePath;
   private static boolean isWAFInstrumentLoaded;
   public static SecureRandom secureRandom = null;

   public static boolean isValid(Object object) {
      return object != null && !object.equals("null") && !object.equals("");
   }

   public static boolean isValid(Collection<?> collectionData) {
      return collectionData != null && !collectionData.isEmpty();
   }

   public static boolean isInvalid(List<?> objects) {
      return objects == null || objects.isEmpty();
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
         try {
            LOGGER.log(Level.SEVERE, " Failed to locate the resource \"{0}\" from class context", new Object[]{resourceName});
            String configFile = getResourceAsPath(cls.getName(), resourceName);
            InputStream var5 = new FileInputStream(configFile);
            LOGGER.log(Level.SEVERE, "Successfully located the resource  \"{0}\" from the path \"{1}\"", new Object[]{resourceName, configFile});
            return var5;
         } catch (FileNotFoundException var4) {
            LOGGER.log(Level.SEVERE, " Exception occured while loading the  \"{0}\" file \"{1}\"", new Object[]{resourceName, var4.getMessage()});
            throw new IllegalStateException(GeneralErrorCode.ERROR_INTERNAL_CONFIG_FILE_NOT_LOADED.name());
         }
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

   private static String getResourcePath() {
      return resourcePath;
   }

   public static String getLibraryPath(String className) {
      String resourceName = className.replaceAll("\\.", "/") + ".class";
      String classLoaderPath = Thread.currentThread().getContextClassLoader().getResource(resourceName).getPath();
      if (classLoaderPath.contains("!")) {
         classLoaderPath = classLoaderPath.substring(5, classLoaderPath.indexOf("!"));
      }

      String libPath = classLoaderPath.substring(0, classLoaderPath.lastIndexOf("/"));
      if (!libPath.endsWith(File.separator)) {
         libPath = libPath + File.separator;
      }

      return libPath;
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
      StringBuilder content = new StringBuilder();
      char[] buffer = new char[1024];
      BufferedReader reader = null;

      try {
         reader = new BufferedReader(new FileReader(file));

         int length;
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
            if (ipSegment == null || ipSegment.isEmpty()) {
               return false;
            }

            int iIpSegment;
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

   public static byte[] toByteArray(InputStream is) throws IOException {
      ByteArrayOutputStream os = new ByteArrayOutputStream();
      StreamUtil.copy(is, os);
      return os.toByteArray();
   }

   public static String getMaskedUrl(String urlString) {
      int index;
      if (urlString != null && (index = urlString.indexOf("?")) != -1) {
         String queryStringStrippedUrl = urlString.substring(0, index + 1);
         return queryStringStrippedUrl + "****";
      } else {
         return urlString;
      }
   }

   public static ScheduledExecutorService getWafScheduler() {
      return WAF_SCHEDULER;
   }

   public static Class<?> forName(String name) throws ClassNotFoundException {
      ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
      return Class.forName(name, false, classLoader);
   }

   public static List<Object> convertObjectToList(Object valObject) {
      List<Object> valueList = new ArrayList<>();
      if (valObject instanceof String[]) {
         Collections.addAll(valueList, (String[])valObject);
      } else if (valObject instanceof List) {
         valueList = (List<Object>)valObject;
      }

      return valueList;
   }

   public static <T> boolean isInvalidCollection(Collection<T> objects) {
      return objects == null || !objects.isEmpty() && objects.stream().filter(Objects::nonNull).count() == 0L;
   }

   public static String getConfigurationDir(boolean endsWithFileSeparator) {
      String libPath = Thread.currentThread().getContextClassLoader().getResource("").getPath();
      File libDir = new File(libPath);
      String serverHomePath = libDir.getParent();
      String confDirPath;
      if (serverHomePath.endsWith(File.separator)) {
         confDirPath = serverHomePath + "conf";
      } else {
         confDirPath = serverHomePath + File.separator + "conf";
      }

      if (endsWithFileSeparator) {
         confDirPath = confDirPath + File.separator;
      }

      return confDirPath;
   }

   public static String getHash(String plainText, String algorithm) {
      byte[] hashed = null;
      MessageDigest digest = null;

      try {
         digest = MessageDigest.getInstance(algorithm);
         hashed = digest.digest(plainText.getBytes(StandardCharsets.UTF_8));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception Occured while calculating Hash Value. Message : {0}", new Object[]{var5.getMessage()});
         return null;
      }

      return getHexValue(hashed);
   }

   public static String getHexValue(byte[] input) {
      char[] b16 = new char[input.length * 2];
      int i = 0;

      for (byte c : input) {
         int low = c & 15;
         int high = (c & 240) >> 4;
         b16[i++] = HEX[high];
         b16[i++] = HEX[low];
      }

      return new String(b16);
   }

   public static final boolean isWAFInstrumentLoaded() {
      return isWAFInstrumentLoaded;
   }

   public static long toLong(Object obj) {
      if (obj == null) {
         return -1L;
      } else if (obj instanceof Long) {
         return (Long)obj;
      } else if (obj instanceof Integer) {
         Integer integer = (Integer)obj;
         return integer.longValue();
      } else {
         return obj instanceof String ? Long.parseLong((String)obj) : -1L;
      }
   }

   public static double toDouble(Object obj) {
      if (obj == null) {
         return -1.0;
      } else if (obj instanceof Double) {
         return (Double)obj;
      } else if (obj instanceof Float) {
         Float flo = (Float)obj;
         return flo.doubleValue();
      } else {
         return obj instanceof String ? Double.parseDouble((String)obj) : -1.0;
      }
   }

   public static int toInt(Object obj) {
      return toInt(obj, -1);
   }

   public static int toInt(Object obj, int defaultVal) {
      if (obj == null) {
         return defaultVal;
      } else if (obj instanceof Integer) {
         return (Integer)obj;
      } else {
         return obj instanceof String ? Integer.parseInt((String)obj) : -1;
      }
   }

   public static boolean toBoolean(String str) {
      return Boolean.parseBoolean(str);
   }

   public static boolean toBoolean(Object obj) {
      return toBoolean(false, obj);
   }

   public static boolean toBoolean(boolean defualtVal, Object obj) {
      if (obj == null) {
         return defualtVal;
      } else if (obj instanceof Boolean) {
         return (Boolean)obj;
      } else {
         return obj instanceof String ? toBoolean((String)obj) : defualtVal;
      }
   }

   public static Properties convertFileAsProperties(String filePath) {
      return convertFileAsProperties(new File(filePath));
   }

   public static Properties convertFileAsProperties(File file) {
      Properties props = new Properties();
      FileInputStream fis = null;

      try {
         fis = new FileInputStream(file);
         props.load(fis);
      } catch (IOException var12) {
         LOGGER.log(Level.SEVERE, "Exception while reading the app.properties file.", (Throwable)var12);
      } finally {
         if (fis != null) {
            try {
               fis.close();
            } catch (IOException var11) {
               LOGGER.log(Level.WARNING, "Exception encountered while closing FileInputStream of app.properties", (Throwable)var11);
            }
         }
      }

      return props;
   }

   public static boolean isBoolean(Object booleanObj) {
      return "true".equals(booleanObj) || "false".equals(booleanObj) || booleanObj instanceof Boolean;
   }

   public static boolean isChar(Object charObj) {
      if (charObj instanceof Character) {
         return true;
      } else {
         String charAsString = charObj.toString();
         return charAsString.length() == 1;
      }
   }

   public static boolean isEmpty(String[] value) {
      return value == null || value.length == 1 && value[0].length() == 0;
   }

   public static Map<String, String[]> toMap(Object value) {
      if (!(value instanceof Map)) {
         return null;
      } else {
         Map valueAsMap = (Map)value;
         Map<String, String[]> normalizedMap = new HashMap<>(valueAsMap.size());

         for (Object key : valueAsMap.keySet()) {
            normalizedMap.put((String)key, convertToArray(valueAsMap.get(key)));
         }

         return normalizedMap;
      }
   }

   public static String[] convertToArray(Object value) {
      if (value instanceof String) {
         return new String[]{(String)value};
      } else if (value instanceof String[]) {
         return (String[])value;
      } else {
         return value instanceof List ? ((List)value).toArray(new String[0]) : null;
      }
   }

   public static String concatStrings(String... strings) {
      StringBuilder sb = new StringBuilder();

      for (String str : strings) {
         sb.append(str);
      }

      return sb.toString();
   }

   public static <E extends Enum<E>> E getEnum(Class<E> enumClass, String enumName, E defaultEnum) {
      if (enumName == null) {
         return defaultEnum;
      } else {
         try {
            return Enum.valueOf(enumClass, enumName);
         } catch (IllegalArgumentException var4) {
            return defaultEnum;
         }
      }
   }

   public static <E extends Enum<E>> E getEnum(Class<E> enumClass, String enumName) {
      return getEnum(enumClass, enumName, null);
   }

   static {
      try {
         secureRandom = SecureRandom.getInstance("SHA1PRNG", "SUN");
      } catch (NoSuchProviderException | NoSuchAlgorithmException var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while creating securerandom instance , exception  : ", (Throwable)var2);
      }

      WAF_SCHEDULER = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
         @Override
         public Thread newThread(Runnable r) {
            Thread thread = new Thread(r, "wafng_scheduler");
            thread.setDaemon(true);
            return thread;
         }
      });

      try {
         Class.forName("com.zoho.waf.instrumentation.WAFInstrumentClassLookup", false, WAFCommonUtil.class.getClassLoader());
         isWAFInstrumentLoaded = true;
      } catch (ClassNotFoundException var1) {
         isWAFInstrumentLoaded = false;
      }
   }
}
