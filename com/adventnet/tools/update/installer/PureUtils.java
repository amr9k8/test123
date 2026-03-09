package com.adventnet.tools.update.installer;

import java.awt.Toolkit;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.RandomAccessFile;
import java.lang.reflect.InvocationTargetException;
import java.util.Enumeration;
import java.util.Vector;

public final class PureUtils {
   private PureUtils() {
   }

   public static int atoi(String val) throws NumberFormatException {
      int sign = 1;
      int i = 0;

      while (i < val.length() && Character.isSpaceChar(val.charAt(i))) {
         i++;
      }

      if (i == val.length()) {
         throw new NumberFormatException(" No Digits ");
      } else {
         if (val.charAt(i) == '-' || val.charAt(i) == '+') {
            if (val.charAt(i) == '-') {
               sign = -1;
            }

            i++;
         }

         int sum;
         for (sum = 0; i < val.length() && Character.isDigit(val.charAt(i)); i++) {
            sum = 10 * sum + (val.charAt(i) - '0');
         }

         while (i < val.length() && Character.isSpaceChar(val.charAt(i))) {
            i++;
         }

         if (i == val.length()) {
            return sum * sign;
         } else {
            throw new NumberFormatException(" Space in Between ");
         }
      }
   }

   public static String replaceStringBySpecifiedString(String origString, String patternArg, String insertStringArg) {
      return replaceStringBySpecifiedString(origString, patternArg, insertStringArg, 0);
   }

   public static String replaceStringBySpecifiedString(String origString, String patternArg, String insertStringArg, int fromArg) {
      int from = fromArg;
      int step = patternArg.length();
      if (fromArg >= 0 && fromArg <= origString.length() - step && step != 0) {
         StringBuffer processedString = new StringBuffer(origString.length());
         if (fromArg > 0) {
            processedString.append(origString.substring(0, fromArg));
         }

         while (true) {
            int to = origString.indexOf(patternArg, from);
            if (to < 0) {
               processedString.append(origString.substring(from));
               return processedString.toString();
            }

            processedString.append(origString.substring(from, to));
            processedString.append(insertStringArg);
            from = to + step;
         }
      } else {
         return origString;
      }
   }

   public static String getCorrectErrorMsg(String msgArg, Throwable throwableArg) {
      return getCorrectErrorMsg(msgArg, throwableArg, null);
   }

   public static String getCorrectErrorMsg(String msgArg, Throwable throwableArg, String fromPosArg) {
      if (throwableArg instanceof InvocationTargetException && ((InvocationTargetException)throwableArg).getTargetException() != null) {
         throwableArg = ((InvocationTargetException)throwableArg).getTargetException();
      }

      String completeMsg = '\n' + msgArg + "\nException Details :\n   Type : " + throwableArg.getClass().getName();
      if (throwableArg.getMessage() != null) {
         completeMsg = completeMsg + "\n   Message : " + throwableArg.getMessage();
      }

      if (fromPosArg != null) {
         CustomOutputStream cusOut = new CustomOutputStream();
         PrintWriter pw = new PrintWriter(cusOut);
         throwableArg.printStackTrace(pw);
         pw.flush();
         pw.close();
         String stackStr = cusOut.getString();
         int startIndex = 0;
         String prefix = throwableArg.getClass().getName() + ": ";
         if (throwableArg.getMessage() != null) {
            prefix = prefix + throwableArg.getMessage();
         }

         if (stackStr.startsWith(prefix)) {
            startIndex = prefix.length();
         }

         int index = stackStr.indexOf(fromPosArg);
         if (index > -1) {
            index = stackStr.indexOf(10, index);
            if (index < 0) {
               index = stackStr.indexOf(fromPosArg);
            }

            if (startIndex >= index) {
               startIndex = 0;
            }

            stackStr = stackStr.substring(startIndex, index);
         }

         completeMsg = completeMsg + "\n   Partial StackTrace : \n\t" + stackStr + '\n';
      }

      return completeMsg;
   }

   public static String getRelativePath(String withRespectToArg, String fileNameArg, String attachIfRelativeArg) {
      int end = withRespectToArg.length() < fileNameArg.length() ? withRespectToArg.length() : fileNameArg.length();
      int i;
      if (System.getProperty("os.name").startsWith("Window")) {
         i = 0;

         while (i < end && Character.toLowerCase(withRespectToArg.charAt(i)) == Character.toLowerCase(fileNameArg.charAt(i))) {
            i++;
         }
      } else {
         i = 0;

         while (i < end && withRespectToArg.charAt(i) == fileNameArg.charAt(i)) {
            i++;
         }
      }

      int numOfDotDotSep = 0;
      if (i < withRespectToArg.length()) {
         if (i != fileNameArg.length()) {
            numOfDotDotSep++;
         }

         int j = i;

         while ((j = withRespectToArg.indexOf(File.separator, j) + 1) > 0) {
            numOfDotDotSep++;
         }
      }

      StringBuffer relativeStr = new StringBuffer();
      if (attachIfRelativeArg != null) {
         relativeStr.append(attachIfRelativeArg);
      }

      for (int j = 0; j < numOfDotDotSep; j++) {
         relativeStr.append(File.separator + "..");
      }

      if (i < fileNameArg.length()) {
         int j = i;
         if (!fileNameArg.startsWith(File.separator, i)) {
            j = fileNameArg.lastIndexOf(File.separator, i);
         } else if (i < withRespectToArg.length()) {
            j = fileNameArg.lastIndexOf(File.separator, i - 1);
         }

         if (j < 0) {
            return fileNameArg;
         }

         relativeStr.append(fileNameArg.substring(j));
      }

      return relativeStr.toString();
   }

   public static String[] getInnerClasses(String classFileArg) {
      if (classFileArg == null) {
         return new String[0];
      } else {
         int index = classFileArg.lastIndexOf(".class");
         if (index < 1) {
            return new String[0];
         } else {
            classFileArg = classFileArg.substring(0, index);
            File classFile = new File(classFileArg);
            String classDir = classFile.getParent();
            String className = classFile.getName();
            return getInnerClasses(className, classDir, true);
         }
      }
   }

   public static String[] getInnerClasses(String classNameArg, String dirNameArg, boolean fullPathArg) {
      if (classNameArg != null && dirNameArg != null) {
         File directory = new File(dirNameArg);
         if (directory.exists() && directory.isDirectory()) {
            final String cls = classNameArg + '$';
            FilenameFilter innerClassFilter = new FilenameFilter() {
               @Override
               public boolean accept(File dir, String name) {
                  return name.startsWith(cls) && name.endsWith(".class");
               }
            };
            String[] fileList = directory.list(innerClassFilter);
            if (fileList == null) {
               return new String[0];
            } else {
               String directoryPath = directory.getAbsolutePath();
               if (fullPathArg) {
                  for (int i = 0; i < fileList.length; i++) {
                     fileList[i] = directoryPath + File.separatorChar + fileList[i];
                  }
               }

               return fileList;
            }
         } else {
            return new String[0];
         }
      } else {
         return new String[0];
      }
   }

   public static String getContentsAsString(String fileNameArg) throws IOException {
      RandomAccessFile rda = null;

      String var3;
      try {
         rda = new RandomAccessFile(fileNameArg, "r");
         byte[] bt = new byte[(int)rda.length()];
         rda.readFully(bt);
         var3 = new String(bt);
      } finally {
         if (rda != null) {
            try {
               rda.close();
            } catch (Exception var10) {
            }
         }
      }

      return var3;
   }

   public static void generateSrcFile(String sourceFileNameArg, String initialSourceArg, boolean createParentDirsArg) throws ProcessedException {
      if (createParentDirsArg) {
         File file = new File(new File(sourceFileNameArg).getParent());
         if (!file.exists()) {
            file.mkdirs();
         }
      }

      generateSrcFile(sourceFileNameArg, initialSourceArg);
   }

   public static void generateSrcFile(String sourceFileNameArg, String initialSourceArg) throws ProcessedException {
      PrintWriter out = null;
      boolean returnValue = true;

      try {
         FileWriter fout = new FileWriter(sourceFileNameArg);
         out = new PrintWriter(fout);
         out.println(initialSourceArg);
         out.close();
      } catch (Exception var5) {
         throw new ProcessedException("Couldn't create file " + sourceFileNameArg, var5);
      }
   }

   public static void generateBeep() {
      Toolkit.getDefaultToolkit().beep();
   }

   public static String getUniqueName(String screenPrefixArg, Vector childVec) {
      Enumeration enum1 = childVec.elements();
      int j = 0;
      int k = 0;

      for (int i = 0; enum1.hasMoreElements(); i++) {
         k = getLastNumeral(enum1.nextElement().toString(), screenPrefixArg);
         if (j < k) {
            j = k;
         }
      }

      return screenPrefixArg + ++j;
   }

   public static String generateUniqueName(String screenPrefixArg, Vector childVec) {
      Enumeration enum1 = childVec.elements();

      for (int i = 0; enum1.hasMoreElements(); i++) {
         if (enum1.nextElement().toString().equals(screenPrefixArg)) {
            return getUniqueName(screenPrefixArg, childVec);
         }
      }

      return screenPrefixArg;
   }

   private static int getLastNumeral(String in, String screenPrefixArg) {
      if (in.startsWith(screenPrefixArg)) {
         String str = in.substring(screenPrefixArg.length());

         try {
            return Integer.valueOf(str);
         } catch (Exception var4) {
            return 0;
         }
      } else {
         return 0;
      }
   }

   public static String getUniqueNewFileName(String dirNameArg, final String filePrefixArg, final String fileSuffixArg) {
      File directory = new File(dirNameArg);
      String[] fileArr = directory.list(new FilenameFilter() {
         @Override
         public boolean accept(File dir, String fileNameArg) {
            return fileNameArg.startsWith(filePrefixArg) && fileNameArg.endsWith(fileSuffixArg);
         }
      });
      int num = 1;

      String newFileName;
      boolean present;
      do {
         present = false;
         newFileName = filePrefixArg + num++ + fileSuffixArg;

         for (int i = 0; i < fileArr.length; i++) {
            if (newFileName.equals(fileArr[i])) {
               present = true;
               break;
            }
         }
      } while (present);

      return newFileName;
   }

   public static void copyFile(String sourceFileArg, String destinationFileArg, boolean createParentDirsArg) throws FileNotFoundException, IOException {
      if (createParentDirsArg) {
         File parent = new File(destinationFileArg).getParentFile();
         if (!parent.exists() && !parent.mkdirs()) {
            throw new IOException(" Unable to create parent directories for " + destinationFileArg);
         }
      }

      copyFile(sourceFileArg, destinationFileArg);
   }

   public static void copyFile(String sourceFileArg, String destinationFileArg) throws FileNotFoundException, IOException {
      RandomAccessFile sourceRAF = null;
      RandomAccessFile destinationRAF = null;
      File destinationFile = new File(destinationFileArg);

      try {
         try {
            sourceFileArg = new File(sourceFileArg).getCanonicalPath();
            destinationFileArg = destinationFile.getCanonicalPath();
         } catch (IOException var14) {
            sourceFileArg = new File(sourceFileArg).getAbsolutePath();
            destinationFileArg = destinationFile.getAbsolutePath();
         }

         if (!sourceFileArg.equals(destinationFileArg)) {
            if (destinationFile.exists()) {
               destinationFile.delete();
            }

            sourceRAF = new RandomAccessFile(sourceFileArg, "r");
            destinationRAF = new RandomAccessFile(destinationFileArg, "rw");
            byte[] byteArr = new byte[(int)sourceRAF.length()];
            sourceRAF.readFully(byteArr);
            destinationRAF.write(byteArr);
            return;
         }
      } finally {
         try {
            if (sourceRAF != null) {
               sourceRAF.close();
            }

            if (destinationRAF != null) {
               destinationRAF.close();
            }
         } catch (IOException var13) {
         }
      }
   }

   public static String moveFile(String fileName, String moveToFileName) {
      File file = new File(fileName);
      File moveToFile = new File(moveToFileName);
      String message = null;
      if (!file.exists()) {
         return null;
      } else {
         if (moveToFile.exists()) {
            if (!moveToFile.delete()) {
               message = "Error: Unable to delete the file " + moveToFile.getAbsolutePath();
            }
         } else {
            String parent = moveToFile.getParent();
            if (parent != null) {
               File parentFile = new File(parent);
               if (!parentFile.isDirectory() && !parentFile.mkdirs()) {
                  message = "Error: Unable to create directory " + parentFile.getAbsolutePath();
               }
            }
         }

         if (!file.renameTo(moveToFile)) {
            message = (message != null ? message + "\n" : "") + "Error: Unable to move file " + file.getAbsolutePath() + " to " + moveToFile.getAbsolutePath();
         }

         return message;
      }
   }

   public static boolean isWindowsPlatform() {
      String os = System.getProperty("os.name");
      return os != null && os.startsWith("Windows");
   }

   public static String makeUpper(String nameArg) {
      char[] value = nameArg.toCharArray();
      value[0] = Character.toUpperCase(value[0]);
      return new String(value);
   }
}
