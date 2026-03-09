package com.adventnet.tools.prevalent;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.StringTokenizer;

public class LUtil {
   private static String dir = System.getProperty("user.dir");
   private static String subDir = "classes";
   private static boolean showBackward = false;
   private static boolean isTrialMacBased = false;
   private static boolean isISMP = false;
   private static String errorCode = null;
   private static String errorMsg = null;
   private static String detErrorMsg = null;
   private static ErrorDetails errorDet = null;
   public static final String licenseBackUpDir = "keybkp";
   public static final String MEAIM = "meiam";
   public static final String MEIAMLOCKFILE = "IT360Configured.lock";
   public static final String TRIALEDITIONDIR = "editionchange";

   public static void showError(String code, String message, String detailMessage, String title, int codeInt) {
      try {
         errorDet = null;
         errorDet = new ErrorDetails(codeInt, code, message, detailMessage);
         OptionDialogInformer error = new OptionDialogInformer();
         if (title.equalsIgnoreCase("ERROR")) {
            error.setDialogType(1);
         } else if (title.equalsIgnoreCase("WARNING")) {
            error.setDialogType(0);
         } else {
            error.setDialogType(2);
         }

         error.setDialogTitle(ToolsUtils.getString(title));
         error.setMessage(ToolsUtils.getString(message));
         error.setDetailedMessage(ToolsUtils.getString(code) + "\n" + ToolsUtils.getString(detailMessage));
         error.showOptionDialog();
      } catch (Error var6) {
         showCMDError(code, message, detailMessage, codeInt);
      }
   }

   public static void showCMDError(String code, String message, String detailMessage, int codeInt) {
      errorDet = null;
      errorDet = new ErrorDetails(codeInt, code, message, detailMessage);
      if (isISMP) {
         setErrorCode(code);
         setErrorMessage(message);
         setDetailedErrorMessage(detailMessage);
      } else {
         System.out.println(ToolsUtils.getString(code) + "\n" + ToolsUtils.getString(message) + "\n" + ToolsUtils.getString(detailMessage));
      }
   }

   public static void setDir(String dirArg) {
      if (dirArg != null) {
         dir = dirArg;
      }
   }

   public static String getDir() {
      return dir;
   }

   public static Date getCurrentDate(Calendar cal) {
      long timeInMillis = cal.getTime().getTime();
      long hours = cal.get(11);
      long minutes = cal.get(12);
      long seconds = cal.get(13);
      long milliseconds = cal.get(14);
      Calendar cal2 = Calendar.getInstance();
      int year = cal.get(1);
      int date = cal.get(5);
      int month = cal.get(2);
      cal2.set(year, month, date);
      long todayTimeInMillis = hours * 60L * 60L * 1000L + minutes * 60L * 1000L + seconds * 1000L + milliseconds;
      long todayStartTimeInMillis = timeInMillis - todayTimeInMillis;
      return new Date(todayStartTimeInMillis);
   }

   public static Date getTheDate(String date, boolean boo) {
      Calendar cal = Calendar.getInstance();
      if (date.equals(" ")) {
         return cal.getTime();
      } else {
         StringTokenizer st = null;
         if (boo) {
            st = new StringTokenizer(date, ":");
         } else {
            st = new StringTokenizer(date, " ");
         }

         if (st.countTokens() != 3) {
            return cal.getTime();
         } else {
            ArrayList array = new ArrayList();

            while (st.hasMoreTokens()) {
               array.add(st.nextToken());
            }

            cal.set(new Integer((String)array.get(0)), new Integer((String)array.get(1)), new Integer((String)array.get(2)));
            return getCurrentDate(cal);
         }
      }
   }

   public static void setLicenseDir(String sDir) {
      subDir = sDir;
   }

   public static String getLicenseDir() {
      return subDir;
   }

   public static int getNewType(String type) {
      if (type.equalsIgnoreCase("Standard")) {
         return 0;
      } else {
         return type.equalsIgnoreCase("Professional") ? 1 : -1;
      }
   }

   public static int getNewCategory(String category) {
      if (category.equalsIgnoreCase("OEM")) {
         return 0;
      } else if (category.equalsIgnoreCase("Enterprise")) {
         return 1;
      } else {
         return category.equalsIgnoreCase("Service Provider") ? 2 : -1;
      }
   }

   public static String getMapping(int type) {
      if (type == 2) {
         return "Carrier";
      } else {
         return type == 1 ? "Enterprise" : "WorkGroup";
      }
   }

   public static void setBackwardSupport(boolean backward) {
      showBackward = backward;
   }

   public static boolean getBackwardSupport() {
      return showBackward;
   }

   public static void setTrialMacSupport(boolean macTrial) {
      isTrialMacBased = macTrial;
   }

   public static boolean isTrialMacBased() {
      return isTrialMacBased;
   }

   public static String getFileName(URL fileUrl) throws Exception {
      String javaVersion = System.getProperty("java.version");
      String fileName = null;
      if (!javaVersion.startsWith("1.4") && !javaVersion.startsWith("1.5") && !javaVersion.startsWith("1.6")) {
         fileName = fileUrl.getFile();
      } else {
         try {
            Class a = Class.forName("java.net.URI");
            Class[] classArray = new Class[]{Class.forName("java.lang.String")};
            Constructor cons = a.getConstructor(classArray);
            Object[] args = new Object[]{fileUrl.toString()};
            Object uri = cons.newInstance(args);
            Method method = a.getMethod("getPath", null);
            fileName = (String)method.invoke(uri, null);
         } catch (Exception var9) {
            throw var9;
         }
      }

      return fileName;
   }

   public static String getUniqueID() {
      String os = System.getProperty("os.name");
      String dir = getDir();
      String ID = null;
      if (os.startsWith("Windows")) {
         String winPath = dir + File.separator + "bin" + File.separator + "UniqueID.exe";
         if (new File(winPath).exists()) {
            ID = execute(winPath + " java");
         }
      } else if (os.startsWith("Sun")) {
         String solPath = dir + File.separator + "bin" + File.separator + "UniqueIDSolaris.sh";
         if (new File(solPath).exists()) {
            ID = execute("sh " + solPath + " java");
         }
      } else if (os.startsWith("HP")) {
         String hpPath = dir + File.separator + "bin" + File.separator + "UniqueIDHP-UX.sh";
         if (new File(hpPath).exists()) {
            ID = execute("sh " + hpPath + " java");
         }
      } else {
         String unixPath = dir + File.separator + "bin" + File.separator + "UniqueIDLinux.sh";
         if (new File(unixPath).exists()) {
            ID = execute("sh " + unixPath + " java");
         }
      }

      int index = ID.indexOf("is");
      if (ID != null && index != -1) {
         String machineID = ID.substring(index + 2);
         return machineID.trim();
      } else {
         System.out.println("The native file is not present");
         return null;
      }
   }

   private static String execute(String s) {
      try {
         Process p = Runtime.getRuntime().exec(s);
         InputStream input = p.getInputStream();
         BufferedReader reader = new BufferedReader(new InputStreamReader(input));
         String buf = "";

         while (true) {
            String temp = reader.readLine();
            if (temp == null) {
               break;
            }

            if (temp.startsWith("Your")) {
               buf = temp;
               break;
            }
         }

         return buf;
      } catch (Exception var6) {
         var6.printStackTrace();
         return "";
      }
   }

   public static File getTheDetailsFile(Class obj) {
      String fileNameArg = "LICENSE_DETAILS";
      File lFile = new File(fileNameArg);
      String dir = getDir();
      if (!lFile.exists()) {
         lFile = new File(dir + File.separatorChar + fileNameArg);
         if (lFile.exists()) {
            return lFile;
         }

         URL fileUrl = obj.getResource("/" + fileNameArg);

         try {
            String fName = getFileName(fileUrl);
            lFile = new File(fName);
         } catch (Exception var6) {
         }
      }

      return lFile;
   }

   public static String[] getUserArray(String licenseFile) {
      String[] userArray = null;

      try {
         InputFileParser parser = new InputFileParser(licenseFile);
         DataClass data = parser.getDataClass();
         ArrayList userList = data.getUserList();
         int size = userList.size();
         userArray = new String[size];

         for (int i = 0; i < size; i++) {
            userArray[i] = (String)userList.get(i);
         }

         return userArray;
      } catch (Exception var7) {
         return null;
      }
   }

   public static String getCompanyName(String licenseFile) {
      String companyName = null;

      try {
         InputFileParser parser = new InputFileParser(licenseFile);
         DataClass data = parser.getDataClass();
         ArrayList userList = data.getUserList();
         User user = data.getUserObject((String)userList.get(0));
         return user.getCompanyName();
      } catch (Exception var6) {
         return null;
      }
   }

   public static void setISMP(boolean b) {
      isISMP = b;
   }

   public static boolean isISMP() {
      return isISMP;
   }

   public static void setErrorCode(String code) {
      errorCode = code;
   }

   public static String getErrorCode() {
      return ToolsUtils.getString(errorCode);
   }

   public static void setErrorMessage(String msg) {
      errorMsg = msg;
   }

   public static String getErrorMessage() {
      return ToolsUtils.getString(errorMsg);
   }

   public static void setDetailedErrorMessage(String msg) {
      detErrorMsg = msg;
   }

   public static String getDetailedErrorMessage() {
      return ToolsUtils.getString(detErrorMsg);
   }

   public static void copyFile(File from, File to) {
      if (from.equals(to)) {
      }

      byte[] buf = new byte[4096];

      try {
         FileInputStream fis = new FileInputStream(from);
         FileOutputStream fos = new FileOutputStream(to);
         int i = 0;

         do {
            i = fis.read(buf);
            if (i != -1) {
               fos.write(buf, 0, i);
            }
         } while (i != -1);

         fis.close();
         fos.close();
      } catch (Exception var6) {
      }
   }

   public static void setErrorDetails(ErrorDetails errorDetail) {
      errorDet = errorDetail;
   }

   public static ErrorDetails getErrorDetails() {
      return errorDet;
   }

   public static void deleteFilesInDir(File dir) {
      String[] files = dir.list();

      for (String file : files) {
         new File(dir.getAbsoluteFile() + File.separator + file).delete();
      }
   }
}
