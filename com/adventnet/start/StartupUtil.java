package com.adventnet.start;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.Window;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.Enumeration;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

public class StartupUtil {
   private static final int MAX_FILES = 10;
   private static Logger logger = Logger.getLogger("StartLog");
   private static StartupUtil startupUtil;
   private static Font defaultFont = null;

   public void initSystemStreams(String logFileName) {
   }

   private void createLogDir() {
      File logDir = new File("./logs/");
      if (!logDir.exists()) {
         logDir.mkdir();
      }
   }

   public static StartupUtil getInstance() {
      if (startupUtil == null) {
         startupUtil = new StartupUtil();
      }

      return startupUtil;
   }

   public void printProperties(Properties props, PrintStream outStream) {
      Enumeration enu = props.propertyNames();

      while (enu.hasMoreElements()) {
         String name = enu.nextElement().toString();
         String value = props.getProperty(name);
         outStream.println("\t" + name + " = " + value);
      }

      outStream.println("");
   }

   public void printStr(String s) {
      logger.log(Level.INFO, s);
   }

   public void printErrStr(String s) {
      logger.log(Level.WARNING, s);
   }

   public void printChar(char c) {
      logger.log(Level.INFO, new Character(c).toString());
   }

   public void printCharErr(char c) {
      logger.log(Level.WARNING, new Character(c).toString());
   }

   public static void centerWindow(Window win) {
      Dimension scrSize = Toolkit.getDefaultToolkit().getScreenSize();
      int x = (scrSize.width - win.getWidth()) / 2;
      int y = (scrSize.height - win.getHeight()) / 2;
      win.setLocation(x, y);
   }

   public static String getString(String str) {
      return str;
   }

   public static Image loadImage(String fileName) {
      return Toolkit.getDefaultToolkit().getImage(fileName);
   }

   public static Font getDefaultFont() {
      if (defaultFont == null) {
         Document clientParamDocument = null;

         try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder dbuilder = factory.newDocumentBuilder();
            clientParamDocument = dbuilder.parse(new File("./conf/clientparameters.conf"));
         } catch (Exception var9) {
            var9.printStackTrace();
         }

         Element root = clientParamDocument.getDocumentElement();
         Node parameterNode = root.getElementsByTagName("PARAMETERS").item(0);
         Element parameterElem = (Element)parameterNode;
         String fontString = parameterElem.getAttribute("DEFAULT_FONT");
         StringTokenizer st = new StringTokenizer(fontString, ",");
         String family = st.nextToken();
         int style = Integer.parseInt(st.nextToken());
         int size = Integer.parseInt(st.nextToken());
         defaultFont = new Font(family, style, size);
      }

      return defaultFont;
   }

   public static void storeProperties(Properties newprops, String confFileName) {
      Properties props = new Properties();
      FileInputStream fis = null;
      FileOutputStream fos = null;

      try {
         if (new File(confFileName).exists()) {
            fis = new FileInputStream(confFileName);
            props.load(fis);
            fis.close();
         }

         Enumeration keys = newprops.propertyNames();

         while (keys.hasMoreElements()) {
            String key = (String)keys.nextElement();
            props.setProperty(key, newprops.getProperty(key));
         }

         fos = new FileOutputStream(confFileName);
         props.store(fos, null);
         fos.close();
      } catch (Exception var15) {
         logger.log(Level.WARNING, "Caught exception: " + var15);
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }

            if (fos != null) {
               fos.close();
            }
         } catch (Exception var14) {
         }
      }
   }

   public static Properties getProperties(String confFileName) {
      Properties props = new Properties();
      FileInputStream fis = null;

      try {
         if (new File(confFileName).exists()) {
            fis = new FileInputStream(confFileName);
            props.load(fis);
            fis.close();
         }
      } catch (Exception var12) {
         logger.log(Level.WARNING, "Caught exception: " + var12);
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }
         } catch (Exception var11) {
         }
      }

      return props;
   }
}
