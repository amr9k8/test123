package com.adventnet.tools.update.installer;

import java.applet.Applet;
import java.awt.Image;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.Hashtable;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import javax.swing.ImageIcon;

public class Utility {
   private static final Hashtable parametersHt = new Hashtable();
   private static String usage = "";
   private static WeakHashMap resourceMap = null;
   private static WeakHashMap imageMap = new WeakHashMap(17);

   private Utility() {
   }

   public static final ImageIcon findImage(String nameArg, Applet appletArg) {
      return findImage(nameArg, appletArg, false);
   }

   public static final ImageIcon findImage(String nameArg, Applet appletArg, boolean reuseArg) {
      ImageIcon imgIcon = null;

      try {
         if (nameArg.equals("")) {
            return null;
         }

         if (reuseArg) {
            imgIcon = (ImageIcon)getKeyIfValuePresent(nameArg, imageMap);
         }

         if (imgIcon == null) {
            imgIcon = getFileNameFromJar(nameArg);
         }

         if (imgIcon == null && appletArg == null) {
            imgIcon = getFileFromAbsolutePath(nameArg);
         }

         if (imgIcon == null && appletArg != null) {
            imgIcon = getTheImage(getURLFromWebServerBase(nameArg, appletArg));
            if (imgIcon == null) {
               imgIcon = getTheImage(getURLFromDocumentBase(nameArg, appletArg));
            }

            if (imgIcon == null) {
               imgIcon = getTheImage(getURLFromCodeBase(nameArg, appletArg));
            }
         }
      } finally {
         if (imgIcon != null && reuseArg) {
            imageMap.put(imgIcon, nameArg);
         }
      }

      if (imgIcon == null) {
         System.err.println("Image " + nameArg + " not found. ");
      }

      return imgIcon;
   }

   public static ImageIcon getResizedIcon(ImageIcon icon, int width, int height) {
      if (icon == null) {
         return icon;
      } else {
         Image dimg = icon.getImage().getScaledInstance(width, height, 4);
         return new ImageIcon(dimg);
      }
   }

   public static final URL findURL(String nameArg, Applet appletArg) {
      URL fileURL = null;
      if (nameArg.equals("")) {
         return null;
      } else {
         if (appletArg != null) {
            fileURL = getURLFromWebServerBase(nameArg, appletArg);
            if (fileURL == null) {
               fileURL = getURLFromDocumentBase(nameArg, appletArg);
            }

            if (fileURL == null) {
               fileURL = getURLFromCodeBase(nameArg, appletArg);
            }
         }

         return fileURL;
      }
   }

   public static ImageIcon getFileFromAbsolutePath(String nameArg) {
      ImageIcon imgIcon = null;

      try {
         File f = new File(nameArg);
         if (f.exists()) {
            String path = f.getAbsolutePath();
            path = path.replace('\\', '/');
            URL url = new URL("file", "", "//" + path);
            if (url != null) {
               imgIcon = getTheImage(url);
            }
         }
      } catch (Exception var5) {
         ConsoleOut.println("Exception getting Image from Absoulte Path");
      }

      return imgIcon;
   }

   public static URL getURLFromAbsolutePath(String nameArg) {
      URL url = null;

      try {
         File f = new File(nameArg);
         if (f.exists()) {
            String path = f.getAbsolutePath();
            path = path.replace('\\', '/');
            url = new URL("file", "", "//" + path);
         }
      } catch (Exception var4) {
         ConsoleOut.println("Exception getting Resource from Absoulte Path");
      }

      return url;
   }

   public static URL getURLFromGetResource(String fileName) {
      String str = fileName;
      if (fileName.indexOf(47) > -1 && !fileName.startsWith("/")) {
         if (fileName.startsWith("./")) {
            str = fileName.substring(1, fileName.length());
         } else {
            str = '/' + fileName;
         }
      }

      URL url = null;

      try {
         url = Utility.class.getResource(str);
      } catch (Exception var4) {
         ConsoleOut.println("Exception getting Resource from : " + str);
         var4.printStackTrace();
      }

      return url;
   }

   public static ImageIcon getFileNameFromJar(String imageFile) {
      ImageIcon imgIcon = null;
      URL url = getURLFromGetResource(imageFile);

      try {
         if (url != null) {
            imgIcon = getTheImage(url);
         }
      } catch (RuntimeException var4) {
         ConsoleOut.println("Exception getting image from the Component Jar");
      }

      return imgIcon;
   }

   public static URL getURLFromCodeBase(String fileName, Applet appletArg) {
      URL url = null;

      try {
         URL codeBase = appletArg.getCodeBase();
         String codeBaseString = codeBase.toString();
         codeBaseString = codeBaseString.replace('\\', '/');
         int index1 = codeBaseString.lastIndexOf("/");
         if (index1 != -1) {
            codeBaseString = codeBaseString.substring(0, index1);
         }

         url = new URL(codeBaseString + "/" + fileName);
      } catch (Exception var6) {
         ConsoleOut.println("Exception getting fileName " + fileName + " from CodeBase");
      }

      return url;
   }

   public static URL getURLFromDocumentBase(String fileName, Applet appletArg) {
      URL url = null;

      try {
         URL docBase = appletArg.getDocumentBase();
         String documentBase = docBase.toString();
         documentBase = documentBase.replace('\\', '/');
         int index1 = documentBase.lastIndexOf("/");
         if (index1 != -1) {
            documentBase = documentBase.substring(0, index1);
         }

         url = new URL(documentBase + "/" + fileName);
      } catch (Exception var6) {
         ConsoleOut.println("Exception getting fileName " + fileName + " from Document Base");
      }

      return url;
   }

   public static URL getURLFromWebServerBase(String fileName, Applet appletArg) {
      URL url = null;
      URL docBaseUrl = appletArg.getDocumentBase();
      int port = docBaseUrl.getPort();
      String host = docBaseUrl.getHost();

      try {
         if (port != -1) {
            url = new URL("http://" + host + ":" + port + "/" + fileName);
         } else {
            url = new URL("http://" + host + ":" + "80" + "/" + fileName);
         }
      } catch (Exception var7) {
         ConsoleOut.println("Exception getting fileName " + fileName + " from WebServer Base!");
      }

      return url;
   }

   public static ImageIcon getTheImage(URL urlArg) {
      ImageIcon icon = null;
      if (urlArg != null && urlArg.toString().endsWith(".png")) {
         try {
            Class cls = Class.forName("com.sun.jimi.core.component.JimiCanvas");
            Constructor cons = cls.getConstructor(URL.class);
            Method meth = cls.getMethod("getImage", null);
            Object obj = cons.newInstance(urlArg);
            Image image = (Image)meth.invoke(obj, null);
            if (image != null) {
               icon = new ImageIcon(image);
            }
         } catch (ClassNotFoundException var7) {
            icon = new ImageIcon(urlArg);
         } catch (NoClassDefFoundError var8) {
            icon = new ImageIcon(urlArg);
         } catch (Throwable var9) {
            System.err.println("ERROR : " + var9.getClass().getName() + " occured. JimiProClasses.zip might not have been added to the classpath.");
            var9.printStackTrace();
         }
      } else {
         icon = new ImageIcon(urlArg);
      }

      return icon;
   }

   public static Object getParameter(String keyArg) {
      return parametersHt.get(keyArg);
   }

   public static void setParameter(String keyArg, Object objArg) {
      parametersHt.put(keyArg, objArg);
   }

   public static void parseAndSetParameters(String[] param, String[] arg) {
      createUsage(param);

      for (int i = 0; i < arg.length; i += 2) {
         int index = arg[i].indexOf("-");
         if (index == -1) {
            usage_error();
         }

         if (arg[i].length() == 1) {
            usage_error();
         }

         String key = arg[i].substring(index + 1);
         String value = arg[i + 1];
         if (value == null) {
            usage_error();
         }

         parametersHt.put(key, value);
      }

      for (int i = 0; i < param.length; i++) {
         if (!parametersHt.containsKey(param[i])) {
            usage_error();
         }
      }
   }

   private static void createUsage(String[] param) {
      for (int i = 0; i < param.length; i++) {
         usage = usage + "-" + param[i] + " " + param[i].toLowerCase() + " ";
      }
   }

   static void usage_error() {
      ConsoleOut.println("Warning Message : Application needs certain parameters. ");
      ConsoleOut.println("Usage: " + usage);
   }

   public static BuilderResourceBundle getBundle(String resourceFile, String locale, Applet appletArg) {
      String nmsResourceDir = null;
      String nmsResourceClassName = null;
      if (appletArg != null) {
         nmsResourceDir = appletArg.getParameter("NMS_RESOURCE_DIRECTORY");
         nmsResourceClassName = appletArg.getParameter("NMS_RESOURCE_CLASSNAME");
      } else {
         nmsResourceDir = (String)getParameter("NMS_RESOURCE_DIRECTORY");
         nmsResourceClassName = (String)getParameter("NMS_RESOURCE_CLASSNAME");
      }

      if (resourceMap == null) {
         resourceMap = new WeakHashMap();
      }

      BuilderResourceBundle resourceBundle = (BuilderResourceBundle)getKeyIfValuePresent(
         nmsResourceDir + ":" + resourceFile + ":" + locale + ":" + nmsResourceClassName, resourceMap
      );
      if (resourceBundle == null) {
         resourceBundle = new BuilderResourceBundle(nmsResourceDir, resourceFile, locale, nmsResourceClassName, appletArg);
         resourceMap.put(resourceBundle, resourceBundle.getIdKey());
      }

      return resourceBundle;
   }

   private static final Object getKeyIfValuePresent(Object valueArg, Map hmArg) {
      if (hmArg.containsValue(valueArg)) {
         for (Entry e : hmArg.entrySet()) {
            if (valueArg.equals(e.getValue())) {
               return e.getKey();
            }
         }
      }

      return null;
   }
}
