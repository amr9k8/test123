package com.adventnet.tools.update.installer;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.Map;
import java.util.StringTokenizer;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.tree.DefaultMutableTreeNode;

public final class Assorted {
   public static Point screenCenter;
   public static final String JRE_MSG = "You would need java compiler for this operation. \nUse JDK and start the builder again. \nPlease ensure that tools.jar is in \nthe classpath of the builder";

   public static byte[] getByteArray(InputStream is) throws IOException {
      int len = 0;
      byte[] buff = new byte[512];

      while (true) {
         if (len == buff.length) {
            byte[] newBuff = new byte[buff.length * 2];
            System.arraycopy(buff, 0, newBuff, 0, len);
            buff = newBuff;
         }

         int r = is.read(buff, len, buff.length - len);
         if (r < 0) {
            byte[] buffer = new byte[len];
            System.arraycopy(buff, 0, buffer, 0, len);
            return buffer;
         }

         len += r;
      }
   }

   public static boolean isDirOkay(File file, boolean create) throws Exception {
      if (file.exists()) {
         if (!file.isDirectory()) {
            System.err.println(file.getAbsolutePath() + " not  a directory");
            return false;
         } else if (file.canWrite() && file.canRead()) {
            return true;
         } else {
            System.err.println(file.getAbsolutePath() + " not readable/writable");
            return false;
         }
      } else {
         return create && file.mkdirs();
      }
   }

   public static String isFileReadable(File file) {
      if (!file.exists()) {
         return file.getAbsolutePath() + " does not exist";
      } else if (!file.isFile()) {
         return file.getAbsolutePath() + " is not a file";
      } else {
         return !file.canRead() ? file.getAbsolutePath() + " is not readable" : null;
      }
   }

   public static String genInstanceName(String clsName, Map nameMapArg) {
      int num = 1;
      int i = 0;
      if ((i = clsName.lastIndexOf(".")) != -1) {
         clsName = clsName.substring(i + 1);
      }

      return genUniqueName(clsName, nameMapArg);
   }

   public static String genUniqueName(String in, Map nameMapArg) {
      int num = 1;
      String name = in + num;

      while (nameMapArg.get(name) != null) {
         name = in + ++num;
      }

      return name;
   }

   public static String genClassNameOnType(String clName, String pkgName) {
      if (pkgName != null && pkgName.trim() != "") {
         clName = pkgName + "." + clName;
      }

      return clName;
   }

   public static String getFullyQualifiedName(String className, String pkgName) {
      return genClassNameOnType(className, pkgName);
   }

   public static String prependBackSlashToDoubleQuote(String valueStr) {
      StringTokenizer st = new StringTokenizer(valueStr, "\"", true);
      String finalString = "";

      while (st.hasMoreTokens()) {
         String tmp = st.nextToken();
         if (tmp.indexOf("\"") != -1) {
            tmp = "\\" + tmp;
         }

         finalString = finalString + tmp;
      }

      return finalString;
   }

   public static String removeBackSlashBeforeDoubleQuote(String valueStr) {
      StringTokenizer st = new StringTokenizer(valueStr, "\\\"", true);
      String finalString = "";

      while (st.hasMoreTokens()) {
         String tmp = st.nextToken();
         if (tmp.indexOf("\\") != -1 && st.hasMoreTokens()) {
            tmp = st.nextToken();
            if (tmp.indexOf("\"") != -1) {
               tmp = "\"";
            } else {
               tmp = "\\" + tmp;
            }
         }

         finalString = finalString + tmp;
      }

      return finalString;
   }

   public static void placeTheWindow(Window win, String place) {
      positionTheWindow(win, place);
      win.setVisible(true);
   }

   public static void positionTheWindow(Window win, String place) {
      if (screenCenter != null) {
         if (place.equals("BottomRight")) {
            win.setLocation(2 * screenCenter.x - win.getSize().width, 2 * screenCenter.y - win.getSize().height - 15);
         } else if (place.equals("TopRight")) {
            win.setLocation(2 * screenCenter.x - win.getSize().width, 15);
         } else if (place.equals("Center")) {
            win.setLocation(screenCenter.x - win.getSize().width / 2, screenCenter.y - win.getSize().height / 2);
         } else if (place.equals("TopCenter")) {
            win.setLocation(screenCenter.x - win.getSize().width / 2, 15);
         } else {
            win.setLocation(screenCenter.x - win.getSize().width, 2 * screenCenter.y - win.getSize().height - 15);
         }
      }
   }

   public static void showJREMessage() {
      Object[] options = new Object[]{"OK", "CANCEL"};
      JOptionPane.showOptionDialog(
         null,
         "You would need java compiler for this operation. \nUse JDK and start the builder again. \nPlease ensure that tools.jar is in \nthe classpath of the builder",
         "Warning",
         -1,
         2,
         null,
         options,
         options[0]
      );
   }

   public static String rectToString(Rectangle lrect) {
      String sx = new Integer(lrect.x).toString();
      String sy = new Integer(lrect.y).toString();
      String sw = new Integer(lrect.width).toString();
      String sh = new Integer(lrect.height).toString();
      return sx + "," + sy + "," + sw + "," + sh;
   }

   public static String stringLayoutConstraints(String[] arr) {
      if (arr == null) {
         return null;
      } else {
         String tmp = "";

         for (int j = 0; j < arr.length; j++) {
            tmp = tmp + arr[j] + " ";
         }

         return tmp;
      }
   }

   public static DefaultMutableTreeNode getNodeTillString(DefaultMutableTreeNode node, String str) {
      DefaultMutableTreeNode gotNode = null;
      if (node.toString().equals(str)) {
         return node;
      } else if (node.isLeaf()) {
         return null;
      } else {
         Enumeration enum1 = node.children();

         for (int i = 0; enum1.hasMoreElements(); i++) {
            DefaultMutableTreeNode newNode = (DefaultMutableTreeNode)enum1.nextElement();
            gotNode = getNodeTillString(newNode, str);
            if (gotNode != null) {
               return gotNode;
            }
         }

         return null;
      }
   }

   public static String arrToSingleStr(String[] arr) {
      String s = "";

      for (int i = 0; i < arr.length; i++) {
         if (i > 0) {
            s = s + ',';
         }

         s = s + arr[i];
      }

      return s;
   }

   public static String[] singleStrToArr(String ss) {
      StringTokenizer st = new StringTokenizer(ss, ",");
      int count = st.countTokens();
      if (count <= 0) {
         return null;
      } else {
         String[] arr = new String[count];

         for (int i = 0; st.hasMoreTokens(); i++) {
            String str = st.nextToken();
            arr[i] = str;
         }

         return arr;
      }
   }

   public static String[] stringToArray(String concatenatedString, String delimitor) {
      StringTokenizer strTok = new StringTokenizer(concatenatedString, delimitor);
      String[] value = new String[strTok.countTokens()];

      for (int i = 0; i < value.length; i++) {
         value[i] = strTok.nextToken();
      }

      return value;
   }

   public static boolean isValidIdentifier(String s) {
      return isValidIdentifier(s, true);
   }

   public static boolean isValidIdentifier(String s, boolean showError) {
      String str = s.trim();
      char[] c = s.toCharArray();
      if (c.length == 0) {
         if (showError) {
            JOptionPane.showMessageDialog(new JFrame(), "    Invalid Field Name", "Rename error", 0);
         }

         return false;
      } else if (!Character.isJavaIdentifierStart(c[0])) {
         if (showError) {
            JOptionPane.showMessageDialog(new JFrame(), "    Invalid Field Name", "Rename error", 0);
         }

         return false;
      } else {
         for (int i = 1; i < c.length; i++) {
            if (!Character.isJavaIdentifierPart(c[i])) {
               if (showError) {
                  JOptionPane.showMessageDialog(new JFrame(), "    Invalid Field Name", "Rename error", 0);
               }

               return false;
            }
         }

         return true;
      }
   }

   public static boolean isValidPackageName(String s) {
      String str = s.trim();
      char[] c = s.toCharArray();
      int j = c.length;
      if (j != 0 && c[j - 1] != '.' && c[0] != '.') {
         for (int i = 0; i < c.length; i++) {
            if (c[i] == '.') {
               if (i + 1 < c.length && c[i + 1] == '.') {
                  return false;
               }

               if (!Character.isJavaIdentifierStart(c[i + 1])) {
                  return false;
               }

               if (!Character.isJavaIdentifierPart(c[i + 1])) {
                  return false;
               }
            } else if (c[i] == ' ') {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static Rectangle stringToRect(String name) {
      StringTokenizer tokens = new StringTokenizer(name, ",");
      int x = 0;
      int y = 0;
      int w = 1;
      int h = 1;
      int num = tokens.countTokens();
      Rectangle r = null;
      if (num >= 4 && num <= 4) {
         try {
            for (int i = 0; i < num; i++) {
               switch (i) {
                  case 0:
                     x = PureUtils.atoi(tokens.nextToken());
                     break;
                  case 1:
                     y = PureUtils.atoi(tokens.nextToken());
                     break;
                  case 2:
                     w = PureUtils.atoi(tokens.nextToken());
                     break;
                  case 3:
                     h = PureUtils.atoi(tokens.nextToken());
                     break;
                  default:
                     return null;
               }
            }

            r = new Rectangle(x, y, w, h);
         } catch (NumberFormatException var9) {
         }

         return r;
      } else {
         return null;
      }
   }

   public static Dimension stringToDim(String name) {
      StringTokenizer tokens = new StringTokenizer(name, ",");
      int w = 1;
      int h = 1;
      int num = tokens.countTokens();
      Dimension r = null;
      if (num >= 2 && num <= 2) {
         try {
            for (int i = 0; i < num; i++) {
               switch (i) {
                  case 0:
                     w = PureUtils.atoi(tokens.nextToken());
                     break;
                  case 1:
                     h = PureUtils.atoi(tokens.nextToken());
                     break;
                  default:
                     return null;
               }
            }

            r = new Dimension(w, h);
         } catch (NumberFormatException var7) {
         }

         return r;
      } else {
         return null;
      }
   }

   public static boolean isValidFileName(String fileName) {
      return isValidFileName(fileName, true);
   }

   public static boolean isValidFileName(String fileName, boolean showError) {
      File f = new File(fileName);
      if (f == null) {
         if (showError) {
            JOptionPane.showMessageDialog(new JFrame(), "Invalid File Name", "Filename error", 0);
         }

         return false;
      } else if (f.isDirectory()) {
         if (showError) {
            JOptionPane.showMessageDialog(new JFrame(), "Invalid File Name", "Filename error", 0);
         }

         return false;
      } else {
         String baseName = GeneralUtility.getBaseName(f.getAbsolutePath(), ".");
         if (!isValidIdentifier(baseName, false)) {
            if (showError) {
               JOptionPane.showMessageDialog(new JFrame(), "Invalid File Name", "Filename error", 0);
            }

            return false;
         } else {
            return true;
         }
      }
   }

   static {
      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      screenCenter = new Point(screenSize.width / 2, screenSize.height / 2);
   }
}
