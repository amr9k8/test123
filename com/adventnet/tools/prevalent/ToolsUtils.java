package com.adventnet.tools.prevalent;

import java.awt.Font;
import java.util.Locale;
import javax.swing.JMenu;
import javax.swing.JMenuItem;

public class ToolsUtils {
   public static Locale locale = new Locale("en", "US");
   public static boolean INTERNATIONALIZE = true;
   static Font default_font = null;
   static ToolsResourceBundle lrb = null;

   public static void setBundleName(String bundleName) {
      ToolsResourceBundle.bundleName = bundleName;
   }

   public static void setFont(Font font) {
      default_font = font;
   }

   public static Font getFont() {
      if (default_font == null) {
         default_font = new Font("Helvetica", 0, 12);
         return default_font;
      } else {
         return default_font;
      }
   }

   public static void setLocale(Locale loc) {
      locale = loc;
   }

   public static void setSearchPath(String path) {
      ToolsResourceBundle.searchPath = path;
   }

   public static String getString(String key) {
      if (key == null) {
         return null;
      } else {
         try {
            String inter = System.getProperty("tools.i18N");
            if (inter != null) {
               Boolean b = new Boolean(inter);
               INTERNATIONALIZE = b;
            }

            if (INTERNATIONALIZE) {
               String language = System.getProperty("tools.language");
               String country = System.getProperty("tools.country");
               if (language != null && country != null) {
                  setLocale(new Locale(language, country));
               }

               String fileName = System.getProperty("tools.propname");
               String path = System.getProperty("tools.proppath");
               if (fileName != null) {
                  setBundleName(fileName);
               }

               if (path != null) {
                  setSearchPath(path);
               }

               if (lrb == null) {
                  lrb = new ToolsResourceBundle(locale);
               }

               String ret = lrb.returnString(key.trim());
               return ret != null && !ret.equals("") ? ret : key.trim();
            } else {
               return key.trim();
            }
         } catch (Throwable var7) {
            return key.trim();
         }
      }
   }

   public static JMenu createJMenu(String name, String mnemonic, char defaultMnemonicChar) {
      String newname = "";
      newname = getString(name);
      if (newname == null || newname.equals("")) {
         newname = name;
      }

      String s = getString(mnemonic);
      char c;
      if (s != null && !s.equals("")) {
         c = s.charAt(0);
      } else {
         c = defaultMnemonicChar;
      }

      if (newname.indexOf(c) == -1) {
         newname = newname + "(" + c + ")";
      }

      JMenu m = new JMenu(newname);
      m.setMnemonic(c);
      return m;
   }

   public static JMenuItem createJMenuItem(String name, String mnemonic, char defaultMnemonicChar) {
      String newname = "";
      newname = getString(name);
      if (newname == null || newname.equals("")) {
         newname = name;
      }

      String s = getString(mnemonic);
      char c;
      if (s != null && !s.equals("")) {
         c = s.charAt(0);
      } else {
         c = defaultMnemonicChar;
      }

      if (newname.indexOf(c) == -1) {
         newname = newname + "(" + c + ")";
      }

      JMenuItem m = new JMenuItem(newname);
      m.setMnemonic(c);
      return m;
   }
}
