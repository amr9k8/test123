package com.adventnet.tools.update.installer;

import java.applet.Applet;
import java.io.File;
import javax.swing.JApplet;

public final class GeneralUtility {
   public static boolean debug = false;
   private static String[] keywords = new String[]{
      "new",
      "instanceof",
      "cast",
      "field",
      "method",
      "null",
      "convert",
      "expr",
      "array",
      "goto",
      "Identifier",
      "boolean",
      "byte",
      "char",
      "short",
      "int",
      "long",
      "float",
      "double",
      "string",
      "void",
      "true",
      "false",
      "this",
      "super",
      "if",
      "else",
      "for",
      "while",
      "do",
      "expression",
      "declaration",
      "import",
      "class",
      "extends",
      "implements",
      "interface",
      "package",
      "private",
      "public",
      "protected",
      "const",
      "static",
      "transient",
      "synchronized",
      "native",
      "final",
      "volatile",
      "abstract",
      "strictfp",
      "throws",
      "error",
      "comment",
      "type",
      "length",
      "inline-return",
      "inline-method",
      "inline-new",
      "break",
      "switch",
      "case",
      "finally",
      "catch",
      "throw",
      "try",
      "continue",
      "return",
      "default"
   };

   public static String getBaseName(String label, String ext) {
      String lastName = "";
      if (label.startsWith("http://")) {
         lastName = getLastName(label, "/");
      } else {
         lastName = getLastName(label, File.separator);
      }

      int index = lastName.lastIndexOf(ext);
      if (index != -1) {
         try {
            return lastName.substring(0, index);
         } catch (Exception var6) {
         }
      }

      return lastName;
   }

   public static String changeForWindows(String input) {
      if (System.getProperty("os.name").startsWith("Window")) {
         input = input.replace('/', '\\');
      }

      return input;
   }

   public static String getLastName(String label, String sep) {
      String tmp = label;
      int i = label.lastIndexOf(sep);
      if (i != -1) {
         tmp = label.substring(i + 1);
      }

      return tmp;
   }

   public static boolean isAppletConstructorPresent(Class cl) {
      Class[] in = new Class[]{Applet.class};

      try {
         cl.getConstructor(in);
         return true;
      } catch (Exception var5) {
         Class[] jap = new Class[]{JApplet.class};

         try {
            cl.getConstructor(jap);
            return true;
         } catch (Exception var4) {
            return false;
         }
      }
   }

   public static String getDirectoryName(String input) {
      int index = input.lastIndexOf(File.separator);
      String classDir;
      if (index != -1) {
         classDir = input.substring(0, index);
      } else {
         classDir = input;
      }

      return classDir;
   }

   public static String replaceBackSlash(String input) {
      if (System.getProperty("os.name").startsWith("Window")) {
         input = input.replace('\\', '/');
      }

      return input;
   }

   public static String genSrcFileNameOnType(String srcFileName, int type) {
      return srcFileName + ".java";
   }

   public static boolean isJavaKeyWord(String input) {
      if (input != null) {
         for (int i = 0; i < keywords.length; i++) {
            if (input.equals(keywords[i])) {
               return true;
            }
         }
      }

      return false;
   }
}
