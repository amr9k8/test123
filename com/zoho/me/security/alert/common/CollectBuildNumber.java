package com.zoho.me.security.alert.common;

import com.adventnet.tools.update.installer.UpdateManager;
import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class CollectBuildNumber {
   private static Logger logger = Logger.getLogger(CollectBuildNumber.class.getName());

   public static void main(String[] args) {
      CollectBuildNumber cbn = new CollectBuildNumber();
      cbn.getBuildNumber();
   }

   public boolean doVersionUpdate(String lastUpdatedVersion) {
      String currentVersion = this.getProductVersion().trim();
      return !lastUpdatedVersion.trim().equalsIgnoreCase(currentVersion);
   }

   public boolean doBuildUpdate(String lastUpdatedBuildNumber) {
      String currentBuildNum = this.getBuildNumber().trim();
      return !lastUpdatedBuildNumber.trim().equalsIgnoreCase(currentBuildNum);
   }

   public String getProductVersion() {
      String version = UpdateManager.getProductVersion("." + File.separator + "conf" + File.separator);
      return version != null ? version : "";
   }

   public String getBuildNumber() {
      File buildInfo = new File(".." + File.separator + "conf" + File.separator + "buildInfo.xml");
      if (buildInfo.exists()) {
         return this.getFromXml(buildInfo);
      } else {
         buildInfo = new File(".." + File.separator + "conf" + File.separator + "product.conf");
         if (buildInfo.exists()) {
            String buildNum = this.getFromProperties(buildInfo, Config.getInstance().getBuildPropName("product.build_number"));
            if (buildNum == null) {
               buildNum = this.getFromProperties(buildInfo, Config.getInstance().getBuildPropName("buildnumber"));
            }

            return buildNum;
         } else {
            buildInfo = new File(".." + File.separator + "html" + File.separator + "About.properties");
            if (buildInfo.exists()) {
               return this.getFromProperties(buildInfo, Config.getInstance().getBuildPropName("BUILD_NUMBER"));
            } else {
               buildInfo = new File(".." + File.separator + "conf" + File.separator + "About.properties");
               if (buildInfo.exists()) {
                  return this.getFromProperties(buildInfo, Config.getInstance().getBuildPropName("BUILD_NUMBER"));
               } else {
                  buildInfo = new File(".." + File.separator + "conf" + File.separator + "build_info.properties");
                  return buildInfo.exists() ? this.getFromProperties(buildInfo, Config.getInstance().getBuildPropName("BUILDNUMBER")) : "";
               }
            }
         }
      }
   }

   private String getFromXml(File buildInfo) {
      try {
         DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder builder = null;
         builder = dbFactory.newDocumentBuilder();
         Document xmlDoc = builder.parse(buildInfo);
         return ((Element)xmlDoc.getElementsByTagName("BUILD").item(0)).getAttribute("number");
      } catch (Exception var5) {
         var5.printStackTrace();
         return null;
      }
   }

   private String getFromProperties(File buildInfo, String key) {
      FileInputStream fis = null;

      try {
         fis = new FileInputStream(buildInfo);
         Properties cProp = new Properties();
         cProp.load(fis);
         return cProp.getProperty(key, null);
      } catch (Exception var15) {
         logger.log(Level.INFO, "Exception while loadPropertiesFile : " + var15.toString() + " , " + buildInfo.getAbsolutePath());
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }
         } catch (Exception var14) {
            logger.log(Level.INFO, "Exception while loadPropertiesFile finally : " + var14.toString());
         }
      }

      return null;
   }
}
