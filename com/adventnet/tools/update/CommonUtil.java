package com.adventnet.tools.update;

import com.adventnet.tools.update.installer.BuilderResourceBundle;
import com.adventnet.tools.update.installer.MessageConstants;
import com.adventnet.tools.update.installer.Utility;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CommonUtil {
   private static final Logger LOGGER = Logger.getLogger(CommonUtil.class.getName());
   public static Object[] objArray = new Object[]{"EQ", "GT", "GE", "LT", "LE"};
   public static int optionLength = 5;
   private static BuilderResourceBundle resourceBundle = null;

   public static int parseOption(String option) {
      if (option == null) {
         return -1;
      } else {
         for (int i = 0; i < optionLength; i++) {
            if (option.equalsIgnoreCase((String)objArray[i])) {
               return i;
            }
         }

         return -1;
      }
   }

   public static String convertfilenameToOsFilename(String filename) {
      String newFilename = null;
      char thisOsFileSeperator = File.separatorChar;
      if (filename == null) {
         return null;
      } else {
         char checkForIndex;
         if (thisOsFileSeperator == '/') {
            checkForIndex = '\\';
         } else {
            checkForIndex = '/';
         }

         return filename.replace(checkForIndex, thisOsFileSeperator);
      }
   }

   public static void createAllSubDirectories(String oldFilepath) {
      String filepath = convertfilenameToOsFilename(oldFilepath);
      File t_filePath = new File(filepath);
      if (filepath.indexOf("/") == -1 && filepath.indexOf("\\") == -1) {
         if (!t_filePath.exists()) {
            File temp = new File(filepath);
            temp.mkdir();
         }
      } else if (!t_filePath.exists()) {
         String subDirectory;
         if (filepath.indexOf("/") != -1) {
            subDirectory = filepath.substring(0, filepath.lastIndexOf("/"));
         } else {
            subDirectory = filepath.substring(0, filepath.lastIndexOf("\\"));
         }

         createAllSubDirectories(subDirectory);
         File temp = new File(subDirectory);
         temp.mkdir();
      }
   }

   public static void deleteFiles(String dirName) {
      File directoryToList = new File(dirName);

      try {
         if (Files.isDirectory(directoryToList.toPath())) {
            for (Path p : getFolderContentsPaths(directoryToList)) {
               deleteFiles(p.toFile().getCanonicalPath());
            }
         }

         Files.deleteIfExists(directoryToList.toPath());
      } catch (IOException var5) {
         LOGGER.log(Level.SEVERE, "Deleting \"" + directoryToList.getAbsolutePath() + "\" Failed.", (Throwable)var5);
         throw new RuntimeException(var5);
      }
   }

   private static List<Path> getFolderContentsPaths(File directoryFile) throws IOException {
      List<Path> subFilesPath = new ArrayList<>();
      DirectoryStream<Path> newDirectoryStream = Files.newDirectoryStream(directoryFile.toPath());

      try {
         for (Path p : newDirectoryStream) {
            subFilesPath.add(p);
         }
      } finally {
         newDirectoryStream.close();
      }

      return subFilesPath;
   }

   public static void displayURL(String url, int displayType) {
      if (displayType == 2) {
         url = "file://" + convertfilenameToOsFilename(url);
      }

      displayURL(url);
   }

   public static void displayURL(String url) {
      String WIN_ID = "Windows";
      String WIN_PATH = "rundll32";
      String WIN_FLAG = "url.dll,FileProtocolHandler";
      String UNIX_PATH = "netscape";
      String UNIX_FLAG = "-remote openURL";
      boolean windows = isWindowsPlatform();
      String cmd = null;

      try {
         if (windows) {
            if (url.startsWith("file")) {
               url = url.replace('/', '\\');
               String curl = "file://" + url.substring(7);
               url = curl;
            }

            cmd = WIN_PATH + " " + WIN_FLAG + " " + url;
            Process p = Runtime.getRuntime().exec(cmd);
         } else {
            openURL(url);
         }
      } catch (IOException var10) {
         System.err.println("Could not invoke browser, command=" + cmd);
         System.err.println("Caught: " + var10);
         Thread th = new Thread(new CommonUtil.BrowserInvoker(null, url));
         th.setPriority(3);
         th.start();
      }
   }

   public static boolean isWindowsPlatform() {
      String osName = System.getProperty("os.name").trim();
      return osName.toLowerCase(Locale.ENGLISH).contains("windows");
   }

   public static void setResourceBundle(String localePropertiesFileName, String language, String country) {
      resourceBundle = Utility.getBundle(localePropertiesFileName, language + "_" + country, null);
   }

   public static BuilderResourceBundle getResourceBundle() {
      return resourceBundle;
   }

   private static void initI18N() {
      String language = System.getProperty("user.language");
      String country = System.getProperty("user.region");
      String localePropertiesFileName = "UpdateManagerResources";
      setResourceBundle(localePropertiesFileName, language, country);
   }

   public static void setResourceBundle(BuilderResourceBundle bundle) {
      if (bundle != null) {
         resourceBundle = bundle;
      } else {
         initI18N();
      }
   }

   public static String getString(String key) {
      return resourceBundle == null ? key : resourceBundle.getString(key);
   }

   public static String getString(String key, String defaultValue) {
      if (key == null) {
         return null;
      } else {
         String resourceValue = getString(key);
         return resourceValue.equals(key) ? defaultValue : resourceValue;
      }
   }

   public static String getString(MessageConstants messageConstants) {
      return getString(messageConstants.getKey(), messageConstants.getMessage());
   }

   public static void printOut(String mess) {
      String message = getString(mess);
      PrintStream appoutStream = getApplicationStream("OUT");
      if (appoutStream != null) {
         appoutStream.println(message);
      } else {
         System.out.println(message);
      }
   }

   public static PrintStream getApplicationStream(String type) {
      Properties sysProps = System.getProperties();
      if (type.equals("ERROR")) {
         return (PrintStream)sysProps.get("syserr.stream");
      } else {
         return type.equals("OUT") ? (PrintStream)sysProps.get("sysout.stream") : null;
      }
   }

   public static void printError(String mess) {
      String message = getString(mess);
      PrintStream apperrStream = getApplicationStream("ERROR");
      if (apperrStream != null) {
         apperrStream.println(message);
      } else {
         System.err.println(message);
      }
   }

   private static void openURL(String url) {
      try {
         String[] browsers = new String[]{"firefox", "google-chrome", "opera", "konqueror", "epiphany", "mozilla", "netscape"};
         String browser = null;

         for (int count = 0; count < browsers.length && browser == null; count++) {
            if (Runtime.getRuntime().exec(new String[]{"which", browsers[count]}).waitFor() == 0) {
               browser = browsers[count];
            }

            Runtime.getRuntime().exec(new String[]{browser, url});
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   static class BrowserInvoker implements Runnable {
      Process p;
      String url;

      public BrowserInvoker(Process pArg, String urlArg) {
         this.p = pArg;
         this.url = urlArg;
      }

      @Override
      public void run() {
         int exitCode = -1;
         if (this.p != null) {
            try {
               exitCode = this.p.waitFor();
            } catch (Exception var3) {
               System.err.println(var3);
            }
         }
      }
   }
}
