package com.zoho.waf.old.rule.policy;

import com.zoho.waf.core.util.CoreFileUtil;
import com.zoho.waf.old.rule.Configuration;
import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleException;
import com.zoho.waf.old.util.error.SystemConfigurationException;
import com.zoho.waf.old.util.error.SystemErrorCode;
import com.zoho.waf.util.XMLUtil;
import com.zoho.waf.util.xml.DOMParserAPI;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

public class WAFPolicy extends Policy {
   private static Map<String, WAFPolicy> rootConfig = new HashMap<>();
   private static List<File> configurationFiles = new ArrayList<>();
   private static final Logger LOGGER = Logger.getLogger(WAFPolicy.class.getName());
   private static long lastUpdatedTime = -1L;
   private static String configPath;
   private static String config;

   public WAFPolicy(Rule parent, Element element) {
      super(parent, element, Policy.POLICY_TYPE.ROOT);
      this.initFlattenedMap();
   }

   public static void init(String identifier, String filePathConfig) throws RuleException, WAFPolicyException, SystemConfigurationException {
      init(identifier, "", filePathConfig);
   }

   public static void init(String identifier, String serverHome, String filePathConfig) throws RuleException, WAFPolicyException, SystemConfigurationException {
      configPath = filePathConfig;
      if (!serverHome.endsWith(File.separator)) {
         serverHome = serverHome + File.separator;
      }

      reset(serverHome);
      if (filePathConfig != null) {
         String[] filePaths = filePathConfig.split(",");

         for (String filePath : filePaths) {
            File file = new File(serverHome + filePath.trim());
            if (!file.isDirectory()) {
               if (file.exists()) {
                  validateFileName(file.getName(), "security", ".xml");
                  configurationFiles.add(file);
               } else {
                  LOGGER.log(Level.INFO, "The file \"{0}\" not found in , server home : {1}  ", new Object[]{file.getName(), serverHome});
               }
            } else {
               for (File childfile : file.listFiles()) {
                  if (childfile.isFile() && "security-http-headerpolicy.xml".equals(childfile.getName())) {
                     configurationFiles.add(0, childfile);
                  } else if (childfile.isFile()
                     && !configurationFiles.contains(childfile)
                     && childfile.getName().startsWith("security")
                     && childfile.getName().endsWith(".xml")) {
                     configurationFiles.add(childfile);
                  }
               }
            }
         }
      }

      initConfigFiles(identifier, serverHome);
      initTempFolder();
   }

   private static void initTempFolder() throws SystemConfigurationException {
      if (CoreFileUtil.tempDirectory == null) {
         throw new SystemConfigurationException(SystemErrorCode.ERROR_TEMP_DIRECTORY_CREATION, "System property \"java.io.tmpdir\" is null");
      } else {
         File tmpDir = new File(CoreFileUtil.tempDirectory);
         if (!tmpDir.isDirectory() && !tmpDir.mkdirs()) {
            throw new SystemConfigurationException(
               SystemErrorCode.ERROR_TEMP_DIRECTORY_CREATION, "Failed to create temp directory :" + CoreFileUtil.tempDirectory
            );
         } else {
            File tempFileUploadDir = new File(CoreFileUtil.tempDirectory, "waf_fileupload");
            if (!tempFileUploadDir.isDirectory() && !tempFileUploadDir.mkdir()) {
               throw new SystemConfigurationException(
                  SystemErrorCode.ERROR_TEMP_DIRECTORY_CREATION,
                  "Failed to create file upload directory \"waf_fileupload\" under temporary directory \"" + CoreFileUtil.tempDirectory + "\""
               );
            }
         }
      }
   }

   private static void initConfigFiles(String identifier, String serverHome) throws WAFPolicyException {
      for (File configFile : configurationFiles) {
         try {
            initConfig(identifier, configFile);
         } catch (Exception var5) {
            LOGGER.log(
               Level.INFO,
               "Exception occurred while init the file {0}, server home : {1} , Exception {2} ",
               new Object[]{configFile.getName(), serverHome, var5.getMessage()}
            );
            throw new WAFPolicyException(WAFPolicyErrorCode.ERROR_POLICY_INVALID);
         }
      }

      if (rootConfig.containsKey(identifier)) {
         doPostProcess(identifier);
      }

      lastUpdatedTime = System.currentTimeMillis();
      LOGGER.log(Level.INFO, "WAF CONFIGURATIONS LOADED SUCCESSFULLY : {0} ", new Object[]{configPath});
   }

   private static void doPostProcess(String identifier) throws WAFPolicyException {
      rootConfig.get(identifier).handleReferredPolicies();
   }

   public static void initConfig(String identifier, File configFile) throws RuleException, WAFPolicyException {
      Document document = null;

      try {
         document = XMLUtil.parse(configFile);
      } catch (SAXException var4) {
         LOGGER.log(Level.SEVERE, var4.getMessage());
      } catch (IOException var5) {
         LOGGER.log(Level.SEVERE, var5.getMessage());
      }

      Element root = document.getDocumentElement();
      initConfig(identifier, root);
   }

   public static void initConfig(String identifier, Element root) throws RuleException, WAFPolicyException {
      if (!rootConfig.containsKey(identifier)) {
         WAFPolicy wafpolicy = new WAFPolicy(null, root);
         rootConfig.put(identifier, wafpolicy);
      }

      if (root != null) {
         rootConfig.get(identifier).init(root);
      }
   }

   static void validateFileName(String fileName, String prefix, String suffix) throws RuleException, WAFPolicyException {
      if (!fileName.startsWith(prefix) || !fileName.endsWith(suffix)) {
         LOGGER.log(
            Level.SEVERE,
            "The name of the {1} file should starts with \"{0}\" and ends with \"{1}\". Hence \"{2}\" is not allowed",
            new Object[]{prefix, suffix, fileName}
         );
         throw new WAFPolicyException(WAFPolicyErrorCode.ERROR_POLICY_FILE_NAME_STANDARD_VIOLATION);
      }
   }

   public static WAFPolicy getRootConfig(String identifier) {
      return rootConfig.containsKey(identifier) ? rootConfig.get(identifier) : null;
   }

   public static WAFPolicy setOrGetRootConfig(String identifier) {
      WAFPolicy policy = getRootConfig(identifier);
      if (policy != null) {
         return policy;
      } else {
         WAFPolicy learnPolicy = new WAFPolicy(null, null);
         learnPolicy.setConfiguration(new Configuration("validation.mode", "learning"));
         rootConfig.put(identifier, learnPolicy);
         return learnPolicy;
      }
   }

   public String toXML() {
      DocumentBuilder docBuilder = DOMParserAPI.getDocumentBuilder();
      Document doc = docBuilder.newDocument();
      Element waf = doc.createElement("waf");
      this.toXML(waf, doc);
      doc.appendChild(waf);

      try {
         return XMLUtil.toString(doc);
      } catch (Exception var5) {
         return null;
      }
   }

   public static void reset(String identifier) {
      if (rootConfig.containsKey(identifier)) {
         rootConfig.get(identifier).resetFlattenedMap();
         rootConfig.remove(identifier);
      }
   }

   public static synchronized boolean reInitConfiguration(String identifier) throws Exception {
      long lastModifiedTime = -1L;

      for (File f : configurationFiles) {
         if (!f.getName().equals("security-waflearnedpolicy.xml")) {
            if (lastModifiedTime < f.lastModified()) {
               lastModifiedTime = f.lastModified();
            }

            if (lastUpdatedTime < lastModifiedTime) {
               break;
            }
         }
      }

      if (lastUpdatedTime >= lastModifiedTime) {
         return false;
      } else if (lastUpdatedTime < lastModifiedTime) {
         reset(identifier);
         initConfigFiles(identifier, identifier);
         return true;
      } else {
         return false;
      }
   }
}
