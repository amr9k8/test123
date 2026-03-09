package com.manageengine.adssp.server.migration;

import com.manageengine.ads.fw.common.util.PropertiesFileUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class OEMRebrandHandler {
   public static Logger logger = Logger.getLogger(OEMRebrandHandler.class.getName());
   public static final String OEM_FILES_DIRECTORY_PATH = "conf" + File.separator + "OEMRebrand";
   public static final String[] SSP_OEM_IMAGES = new String[]{
      "adssp-logo.gif",
      "adssp-logo.png",
      "adssp-logo-b.png",
      "me-adssp-logo-b.png",
      "ssp-logo-b@2x.png",
      "ssp-logo-w@2x.png",
      "integration-products.png",
      "integration-products@2x.png",
      File.separator + "logos" + File.separator + "adssp-gina-logo.png"
   };
   public static final String[] SSP_WEBCLIENT_IMAGES = new String[]{
      "me-ssp-logo-b.png",
      "me-ssp-logo-w.png",
      "ssp-login-logo.png",
      "ssp-logo-b@2x.png",
      "ssp-logo-w.png",
      "ssp-logo-w@2x.png",
      "adap-logo-login.svg",
      "admp-logo-login.svg",
      "erp-logo-login.svg",
      "o365-logo-login.svg",
      "ssp-workflow.png",
      File.separator + "configuration" + File.separator + "cached-credentials-update.png",
      File.separator + "configuration" + File.separator + "gina-manual-installation.png",
      File.separator + "configuration" + File.separator + "gina-manual-installation1.png"
   };

   public static void main(String[] args) {
      String oem_img_src_dir = args[0] + File.separator + "conf" + File.separator + "OEMRebrand" + File.separator + "Zmonit" + File.separator + "images";
      String oem_img_dest_dir = args[0] + File.separator + "webapps" + File.separator + "adssp" + File.separator + "images";
      String webclient_img_src_dir = args[0]
         + File.separator
         + "conf"
         + File.separator
         + "OEMRebrand"
         + File.separator
         + "Zmonit"
         + File.separator
         + "webclient"
         + File.separator
         + "images";
      String webclient_img_dest_dir = args[0]
         + File.separator
         + "webapps"
         + File.separator
         + "adssp"
         + File.separator
         + "webclient"
         + File.separator
         + "images";

      try {
         logger.log(Level.INFO, "ZMONIT ADSSP Rebrand Action Started ... :: ");
         Properties productProps = getProductSettingsProperties(args[0]);
         Properties sspRebrandProps = getSSPRebrandProperties(args[0]);
         if (Boolean.parseBoolean(productProps.getProperty("product.rebranding_enabled", "false"))) {
            logger.info("ZMONIT ADSSP Rebranding is already enabled");
         } else {
            productProps.setProperty("product.rebranding_enabled", "true");
            productProps.setProperty("product.rebranding_name", sspRebrandProps.getProperty("productname"));
            storeProductSettingsProperties(productProps, args[0]);
         }

         for (String sspOemImage : SSP_OEM_IMAGES) {
            Path sourcePath = Paths.get(oem_img_src_dir + File.separator + sspOemImage);
            Path destinationPath = Paths.get(oem_img_dest_dir + File.separator + sspOemImage);
            FileUtil.replaceFile(sourcePath, destinationPath, false);
            logger.info("Image replaced :: " + sspOemImage);
         }

         for (String sspWebclientImage : SSP_WEBCLIENT_IMAGES) {
            Path sourcePath = Paths.get(webclient_img_src_dir + File.separator + sspWebclientImage);
            Path destinationPath = Paths.get(webclient_img_dest_dir + File.separator + sspWebclientImage);
            FileUtil.replaceFile(sourcePath, destinationPath, false);
            logger.info("Image replaced :: " + sspWebclientImage);
         }

         Path srcPath = Paths.get(webclient_img_src_dir + File.separator + "ssp-logo-w@2x.png");
         Path destPath = Paths.get(oem_img_dest_dir + File.separator + "logos" + File.separator + "customLogo.png");
         FileUtil.replaceFile(srcPath, destPath, false);
         Path splashSrcPath = Paths.get(oem_img_src_dir + File.separator + "splash.png");
         Path splashDestPath = Paths.get(args[0] + File.separator + "images" + File.separator + "splash.png");
         FileUtil.replaceFile(splashSrcPath, splashDestPath, false);
         File resources = new File(args[0] + File.separator + "resources" + File.separator + "adssp");
         modifyKeysInPropertyFiles(resources, sspRebrandProps);
         replaceKeysInPropertyFiles(args[0], resources);
         findAndReplaceTextInFile(
            args[0], "conf" + File.separator + "adssp" + File.separator + "System-Utility.xml", "images/me-adssp-logo-b.png", "images/logos/customLogo.png"
         );
         findAndReplaceTextInFile(
            args[0],
            "conf" + File.separator + "adssp" + File.separator + "SSPMobileSettings.xml",
            "UNIQUE_ID=\"SSPMobileAppSettings:UNIQUE_ID:1\"",
            "UNIQUE_ID=\"SSPMobileAppSettings:UNIQUE_ID:1\" MOBILE_LOGO=\"images/adssp-logo.png\" "
         );
         findAndReplaceTextInFile(
            args[0], "conf" + File.separator + "wrapper.conf", "ManageEngine ADSelfService Plus", sspRebrandProps.getProperty("displayname")
         );
         findAndReplaceTextInFile(args[0], "conf" + File.separator + "wrapper.conf", "ADSelfServicePlus", sspRebrandProps.getProperty("displayname"));
         findAndReplaceTextInFile(
            args[0], "conf" + File.separator + "startupmsgs.txt", "ManageEngine ADSelfService Plus", sspRebrandProps.getProperty("displayname")
         );
         findAndReplaceTextInFile(
            args[0], "conf" + File.separator + "TrayIconInfo.xml", "ManageEngine ADSelfService Plus", sspRebrandProps.getProperty("displayname")
         );
         findAndReplaceTextInFile(args[0], "conf" + File.separator + "TrayIconInfo.xml", "ADSelfService Plus", sspRebrandProps.getProperty("displayname"));
         findAndReplaceTextInFile(
            args[0], "bin" + File.separator + "ADSelfService_Enroll.hta", "ADSelfService Plus", sspRebrandProps.getProperty("displayname")
         );
         findAndReplaceTextInFile(
            args[0],
            "resources" + File.separator + "Dependencies" + File.separator + "NPSExtension" + File.separator + "setupNpsExtension.ps1",
            " ADSelfService Plus ",
            " " + sspRebrandProps.getProperty("displayname") + " "
         );
         findAndReplaceTextInFile(
            args[0],
            "resources" + File.separator + "Dependencies" + File.separator + "NPSExtension" + File.separator + "setupNpsExtension.ps1",
            "\"ADSelfService Plus ",
            "\"" + sspRebrandProps.getProperty("displayname") + " "
         );
         findAndReplaceTextInFile(
            args[0],
            "resources" + File.separator + "Dependencies" + File.separator + "IISMFAModule" + File.separator + "setupIISMFAModule.ps1",
            " ADSelfService Plus ",
            " " + sspRebrandProps.getProperty("displayname") + " "
         );
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Error in ZMONIT ADSSP Rebrand Action :: " + var13.getMessage(), (Throwable)var13);
      }

      logger.log(Level.INFO, "ZMONIT ADSSP Rebrand Action Ended ... :: ");
   }

   private static void findAndReplaceTextInFile(String home, String fileName, String searchText, String modifyText) {
      String filePath = home + File.separator + fileName;

      try {
         Path path = Paths.get(filePath);
         List<String> lines = Files.readAllLines(path);
         List<String> modifiedLines = lines.stream().map(line -> {
            return line.replace(searchText, modifyText);
         }).collect(Collectors.toList());
         Files.write(path, modifiedLines);
         logger.info("Rebranding Text replaced successfully:: ");
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Error in findAndReplaceTextInFile method :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   private static Properties getProductSettingsProperties(String home) {
      Properties productSettings = new Properties();

      try {
         productSettings = PropertiesFileUtil.getPropertiesFromFile(home + File.separator + "conf" + File.separator + "product.conf");
         logger.info("properties " + productSettings);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error in getProductSettingsProperties method :: " + var3.getMessage(), (Throwable)var3);
      }

      return productSettings;
   }

   private static Properties getSSPRebrandProperties(String home) {
      Properties props = new Properties();

      try {
         props = PropertiesFileUtil.getPropertiesFromFile(
            home + File.separator + "conf" + File.separator + "OEMRebrand" + File.separator + "Zmonit" + File.separator + "copyright.conf"
         );
         props.putAll(
            PropertiesFileUtil.getPropertiesFromFile(
               home + File.separator + "conf" + File.separator + "OEMRebrand" + File.separator + "Zmonit" + File.separator + "rebrandProps.conf"
            )
         );
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error in getSSPRebrandProperties method :: " + var3.getMessage(), (Throwable)var3);
      }

      return props;
   }

   private static void storeProductSettingsProperties(Properties props, String home) {
      try {
         String productSettingsFile = home + File.separator + "conf" + File.separator + "product.conf";
         PropertiesFileUtil.updatePropertiesFile(props, productSettingsFile);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error in storeProductSettingsProperties method :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   private static void replaceKeysInPropertyFiles(String home, File destinationResource) {
      FileOutputStream out = null;

      try {
         File sourceResource = new File(
            home + File.separator + "conf" + File.separator + "OEMRebrand" + File.separator + "Zmonit" + File.separator + "resources"
         );
         File[] fileList = sourceResource.listFiles();
         if (fileList != null) {
            for (File file : fileList) {
               String destinationPath = destinationResource.getAbsolutePath() + File.separator + file.getName();
               Properties destinationProps = PropertiesFileUtil.getPropertiesFromFile(destinationPath);
               Properties keysToBeReplaced = PropertiesFileUtil.getPropertiesFromFile(file.getAbsolutePath());

               for (Entry map : keysToBeReplaced.entrySet()) {
                  String key = String.valueOf(map.getKey());
                  if (destinationProps.containsKey(key)) {
                     destinationProps.setProperty(key, keysToBeReplaced.getProperty(key));
                  }
               }

               out = new FileOutputStream(destinationPath);
               destinationProps.store(out, null);
            }
         }
      } catch (Exception var23) {
         logger.log(Level.SEVERE, "Error in replaceKeysInPropertyFiles method :: " + var23.getMessage(), (Throwable)var23);
      } finally {
         try {
            CommonUtil.closeResources(out);
         } catch (Exception var22) {
            logger.log(Level.SEVERE, "Exception in closeResources method :: " + var22.getMessage(), (Throwable)var22);
         }
      }
   }

   private static void modifyKeysInPropertyFiles(File file, Properties rebrandingProps) {
      FileInputStream in = null;
      FileOutputStream out = null;

      try {
         if (file.isDirectory()) {
            File[] fileList = file.listFiles();

            for (File f : fileList) {
               modifyKeysInPropertyFiles(f, rebrandingProps);
            }

            return;
         }

         String fileName = file.getName();
         int dotIndex = fileName.lastIndexOf(46);
         String extension = dotIndex == -1 ? "" : fileName.substring(dotIndex + 1);
         if (extension.equalsIgnoreCase("properties")) {
            in = new FileInputStream(file);
            Properties props = new Properties();
            props.load(in);
            in.close();
            Properties newProps = new Properties();

            for (Entry map : props.entrySet()) {
               String value = String.valueOf(map.getValue());
               value = value.replaceAll("(?i)support@adselfserviceplus.com", rebrandingProps.getProperty("supportmailid"));
               value = value.replaceAll("(?i)www.adselfserviceplus.com", rebrandingProps.getProperty("prodUrl"));
               value = value.replaceAll("(?i)ManageEngine ADSelfService Plus", rebrandingProps.getProperty("displayname"));
               value = value.replaceAll("(?i)ADSelfService Plus", rebrandingProps.getProperty("displayname"));
               value = value.replaceAll("(?i)ADSelfServicePlus ", rebrandingProps.getProperty("displayname") + " ");
               value = value.replaceAll("(?i)ADSelfService ", rebrandingProps.getProperty("displayname") + " ");
               value = value.replaceAll("(?i)ADSelfService_Plus_", rebrandingProps.getProperty("displayname"));
               value = value.replaceAll("(?i)ADSSP ", rebrandingProps.getProperty("displayname") + " ");
               value = value.replaceAll("(?i)ADManager Plus", rebrandingProps.getProperty("admp_displayname"));
               value = value.replaceAll("(?i)ServiceDesk Plus", rebrandingProps.getProperty("sdp_displayname"));
               value = value.replaceAll("(?i)ManageEngine ", rebrandingProps.getProperty("company_name") + " ");
               value = value.replaceAll("(?i)ZOHO Corp", rebrandingProps.getProperty("company_name"));
               value = value.replaceAll("(?i)Zoho Corp", rebrandingProps.getProperty("company_name"));
               value = value.replaceAll("(?i)ZOHO Corp Inc", rebrandingProps.getProperty("company_name"));
               value = value.replaceAll("(?i)ZohoCorp", rebrandingProps.getProperty("company_name"));
               value = value.replaceAll("(?i)zohocorp", rebrandingProps.getProperty("company_name"));
               value = value.replaceAll("(?i)zoho", rebrandingProps.getProperty("company_name"));
               value = value.replaceAll("(?i)https\\://store.manageengine.com/self-service-password/index.html", rebrandingProps.getProperty("contacturl"));
               value = value.replaceAll("(?i)mes@ZMONIT.com.cn", rebrandingProps.getProperty("supportmailid"));
               value = value.replaceAll("(?i)noreply@adselfserviceplus.com", rebrandingProps.getProperty("supportmailid"));
               newProps.setProperty(String.valueOf(map.getKey()), value);
            }

            out = new FileOutputStream(file);
            newProps.store(out, null);
            out.close();
            logger.info("Completed replacing file:" + file.getAbsolutePath());
            return;
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Error in modifyKeysInPropertyFiles method :: " + var21.getMessage(), (Throwable)var21);
         return;
      } finally {
         try {
            CommonUtil.closeResources(in, out);
         } catch (Exception var20) {
            logger.log(Level.SEVERE, "Exception in closeResources method :: " + var20.getMessage(), (Throwable)var20);
         }
      }
   }
}
