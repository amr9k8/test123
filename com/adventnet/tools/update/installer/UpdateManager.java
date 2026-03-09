package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.FeatureCompInfo;
import com.adventnet.tools.update.FeaturePrdVersionInfo;
import com.adventnet.tools.update.FeatureVersionComp;
import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import com.adventnet.tools.update.XmlParser;
import com.zoho.tools.CertificateUtil;
import com.zoho.tools.util.CryptoHelper;
import com.zoho.tools.util.FileUtil;
import com.zoho.tools.util.ProxyProperties;
import com.zoho.update.state.StateKeeper;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Properties;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.JOptionPane;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

public class UpdateManager implements UpdateManagerInterface {
   private static Logger out = Logger.getLogger(UpdateManager.class.getName());
   private static String confProductName = null;
   private static String confProductVersion = null;
   private static String confSubProductName = null;
   private static boolean registryEntriesBackUpRestore = false;
   private static String confEdition = null;
   private static String helpXmlFilePath = null;
   private static String helpHtmlFilePath = null;
   private static String confDomainName = null;
   private String message = "";
   public static final int OK = 0;
   public static final int OKBUTNEEDSPATCH = 1;
   public static final int NEEDSPATCH = 2;
   public static final int UNKNOWN = 3;
   private static String updateFilePath = ".";
   private static boolean commandLineBoolean = false;
   private static boolean fromMainBoolean = false;
   private static UpdateManagerUI ui = null;
   private static String language = null;
   private static String country = null;
   private static String localePropertiesFileName = "UpdateManagerResources";
   private static ParameterObject po = null;
   private String homeDir = ".";
   private String option = null;
   private String patchVersion = null;
   private String installDir = null;
   private static String patchPath = null;
   private String certPath = null;
   private boolean displayNameAsVersion = true;
   private boolean actVersion = false;
   private boolean dispVersion = false;
   private boolean cgui = false;
   private static boolean performPreValidation = true;
   private static boolean isInvokedForAutoApplyOfPatches = false;
   private static String validationClass = null;
   private static String alreadyCompletedPrePostClassName = null;
   private static UpdateState ustate = null;
   private static Hashtable<String, String> productStats = null;
   private static Properties generalProps = null;
   private static int alreadyAppliedPatchesCount = 0;
   private static int successfullyAppliedPatchesCount = 0;
   private static boolean rotateKeys = false;
   private static String readmeVersion = null;
   private static String readmeEdition = null;
   private static boolean isInvokedFromAutoUpgrade = false;
   private static String patchesCompatibilityVerifier_implementationClass = null;
   private static InstanceConfig instanceConfig;
   private final FilenameFilter ppmFileFilter = new FilenameFilter() {
      @Override
      public boolean accept(File dir, String name) {
         return name.endsWith(".ppm");
      }
   };

   public static UpdateState getUpdateState() {
      return ustate;
   }

   static void resetUpdateState() {
      ustate = new UpdateState();
   }

   public static void setResourceBundle(String bundle) {
      localePropertiesFileName = bundle;
   }

   public static UpdateManagerUI getUi() {
      return ui;
   }

   public static String getLanguage() {
      return language.toLowerCase();
   }

   public static String getCountry() {
      return country;
   }

   public UpdateManager(String confPath, String homePath) {
      String homeDir = homePath;
      if (homePath == null || homePath.equals(".")) {
         homeDir = System.getProperty("user.dir");
      }

      UpdateManagerUtil.setHomeDirectory(homeDir);
      commandLineBoolean = true;
      String confFileLocation = UpdateManagerUtil.getHomeDirectory() + File.separator + confPath;
      readConfFile(confFileLocation);
   }

   public static String getDomain() {
      try {
         if (confDomainName == null) {
            readConfFile(UpdateManagerUtil.getHomeDirectory() + File.separator + updateFilePath);
         }

         return confDomainName;
      } catch (Throwable var1) {
         out.log(Level.SEVERE, var1.getMessage(), var1);
         return null;
      }
   }

   @Override
   public void init() {
      String confFileLocation = UpdateManagerUtil.getHomeDirectory() + File.separator + updateFilePath;
      boolean confBoolean = readConfFile(confFileLocation);
      if (confBoolean) {
         i18N();
         ustate = new UpdateState();
         if (commandLineBoolean) {
            out.info(CommonUtil.getString("Invoking UpdateManager in CMD mode"));
            this.invokeUpdate();
         } else {
            out.info(CommonUtil.getString("Invoking UpdateManager in UI mode"));
            ui = new UpdateManagerUI(confProductName, confSubProductName, fromMainBoolean);
         }
      }
   }

   @Override
   public void setVisible(boolean visible) {
      if (ui != null) {
         ui.setVisible(visible);
      }
   }

   public UpdateManager() {
   }

   public UpdateManager(String[] args) {
      this.initialize(args);
      if (!commandLineBoolean && GraphicsEnvironment.isHeadless()) {
         ConsoleOut.println(CommonUtil.getString(MessageConstants.HEADLESS_MACHINE));
         commandLineBoolean = true;
      }

      readInstanceConfig();
      if (this.isKeyStoreLoadingFailedInFIPS()) {
         try {
            CertificateUtil.migrateKeyStoreInFIPS();
         } catch (Exception var3) {
            out.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
         }
      }
   }

   public void initialize(String[] args) {
      productStats = null;
      productStats = new Hashtable<>();
      String usage = "Options:\n [-help -> Displays the available options.]\n\n\tMandatory arguments:\n\t [-u (Directory path where update_conf.xml is present)]\n\tOptional arguments:\n\t [-h (The product home directory path)]\n\t [-g -> To invoke Update Manger in GUI mode (default mode)]\n\n\tCommand Line Options:\n\t [-c -> To invoke Update Manager in command line]\n\t\t [i -> Install the patch]\n\t\t [u -> Uninstall the patch]\n\n\t\t [c -> import certificate]\n\t\t [v -> to view the installed ServicePack versions]\n\t [-ppmPath (Path of Patch(or PPM) file)]\n\t [-certPath (Certificate file path)]\n\t [-version (Display name of specific verion to uninstall)]\n\t [-actversion (Version of the patch to uninstall)]\n\t [-language (language(lowercase two-letter ISO-639 code))]\n\t [-country (country(uppercase two-letter ISO-3166 code))]\n\t [-fileName (Path of the properties file for Update Manager)]\n\t [-ppmInfo (Path of Patch(or PPM) file)]\n ";
      int length = args.length;

      for (int i = 0; i < length; i++) {
         if (!args[i].trim().equals("/usr/bin/x-terminal-emulator")
            && !args[i].trim().equals("/usr/bin/gnome-terminal")
            && !args[i].equals("--")
            && !args[i].trim().equals("-e")
            && !args[i].trim().equals("cmd")
            && !args[i].trim().equals("/c")
            && !args[i].trim().equals("start")
            && !args[i].trim().equals("/bin/bash")) {
            if (args[i].trim().equals("-help")) {
               ConsoleOut.println(usage);
               System.exit(0);
            } else if (args[i].trim().equals("-u")) {
               if (++i < length) {
                  updateFilePath = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equals("-h")) {
               if (++i < length) {
                  this.homeDir = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equals("-c")) {
               commandLineBoolean = true;
            } else if (args[i].trim().equals("-option")) {
               if (++i < length) {
                  this.option = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equals("-certPath")) {
               if (++i < length) {
                  this.certPath = args[i].trim();

                  try {
                     this.certPath = new File(this.certPath).getCanonicalPath();
                  } catch (IOException var11) {
                     ConsoleOut.print(
                        "Problem while forming CanonicalPath of the certificate file. Try with proper path or contact support. \n" + var11.getMessage()
                     );
                     System.exit(0);
                  }
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equals("-cgui")) {
               this.cgui = true;
            } else if (args[i].trim().equals("-ppmPath")) {
               if (++i < length) {
                  patchPath = args[i].trim();

                  try {
                     patchPath = new File(patchPath).getCanonicalPath();
                  } catch (IOException var10) {
                     displayMessage(
                        MessageFormat.format(
                           "Problem while getting the path of the patch file. HINT: It might be due to some locale-specific/foreign characters'' presence in the patch path : {0}. Try replacing the patch(PPM file) to a proper path by removing the locale-specific/foreign characters.",
                           patchPath
                        ),
                        "PPM file path issue",
                        0
                     );
                     System.exit(0);
                  }
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equals("-actversion")) {
               this.actVersion = true;
               if (++i < length && !this.dispVersion) {
                  this.displayNameAsVersion = false;
                  this.patchVersion = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equals("-version")) {
               this.dispVersion = true;
               if (++i < length && !this.actVersion) {
                  this.patchVersion = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equals("-g")) {
               commandLineBoolean = false;
            } else if (args[i].trim().equals("-language")) {
               if (++i < length) {
                  language = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equals("-country")) {
               if (++i < length) {
                  country = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equals("-fileName")) {
               if (++i < length) {
                  localePropertiesFileName = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().startsWith("-D")) {
               String str = args[i].trim();
               int index = str.indexOf("=");
               if (index != -1) {
                  String key = str.substring(2, index);
                  String value = str.substring(str.lastIndexOf("=") + 1);
                  System.getProperties().put(key, value);
               }
            } else if (args[i].trim().startsWith("-ppmInfo")) {
               if (++i < length) {
                  String ppmPath = args[i].trim();
                  this.displayPPMInfo(ppmPath);
                  System.exit(0);
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().startsWith("-skip.prevalidation")) {
               if (++i < length) {
                  performPreValidation = !Boolean.parseBoolean(args[i].trim());
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().startsWith("-alreadyCompletedPrePostClassName")) {
               if (++i < length) {
                  alreadyCompletedPrePostClassName = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().startsWith("-alreadyAppliedPatchesCount")) {
               if (++i < length) {
                  alreadyAppliedPatchesCount = Integer.parseInt(args[i].trim());
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().equalsIgnoreCase("-a")) {
               isInvokedForAutoApplyOfPatches = true;
            } else if (args[i].trim().equalsIgnoreCase("-au")) {
               isInvokedFromAutoUpgrade = true;
               isInvokedForAutoApplyOfPatches = true;
               commandLineBoolean = true;
            } else if (args[i].trim().startsWith("-pcv") && isInvokedFromAutoUpgrade) {
               if (++i < length) {
                  patchesCompatibilityVerifier_implementationClass = args[i].trim();
               } else {
                  ConsoleOut.println(usage);
                  System.exit(0);
               }
            } else if (args[i].trim().startsWith("-rotate.keys")) {
               rotateKeys = true;
            } else if (args[i].trim().startsWith("-readmeVersion")) {
               i++;
               if (readmeVersion == null) {
                  readmeVersion = args[i];
               }
            } else if (args[i].trim().startsWith("-readmeEdition")) {
               i++;
               if (readmeEdition == null) {
                  readmeEdition = args[i];
               }
            } else if (args[i].trim().startsWith("-migrationStates")) {
               i++;

               try {
                  StateKeeper.loadFromFile(Paths.get(args[i]).toString());
               } catch (IOException var9) {
                  out.log(Level.WARNING, var9.getMessage(), (Throwable)var9);
               }
            } else {
               ConsoleOut.println(usage);
               System.exit(0);
            }
         }
      }

      if (this.homeDir == null || this.homeDir.equals(".")) {
         this.homeDir = System.getProperty("user.dir");
      }

      UpdateManagerUtil.setHomeDirectory(this.homeDir);
      if (readmeEdition == null && readmeVersion == null) {
         out.log(Level.INFO, "Deleting the readme.props file if exists :: {0}", getReadMePropFile().toFile().delete());
      }
   }

   public void invokeNewUM(String ppmpath) {
      fromMainBoolean = true;
      this.init();
      ui.init();
      ui.setPPMPath(ppmpath);
      ui.showUI(true);
      if (getAlreadyCompletedPrePostClassName() != null
         && (
            !CertificateUtil.isKeyStoreExists(this.homeDir + File.separator + "conf")
               || PatchIntegrityVerifier.verifyPatch(
                     ppmpath, UpdateManagerUtil.getHomeDirectory() + File.separator + "conf", getInstanceConfig().getKeyStorePassword()
                  )
                  == PatchIntegrityState.SIGNATURE_DOES_NOT_MATCH
         )) {
         ui.importCertificateActionPerformed();
      }

      if (ui.validateTheFile(ppmpath, performPreValidation)) {
         this.continueInstallation(ppmpath);
      }
   }

   public void continueInstallation(String ppmpath) {
      ui.callActionPerformed(ppmpath);
   }

   static void i18N() {
      if (language == null) {
         language = System.getProperty("user.language");
      }

      if (country == null) {
         country = System.getProperty("user.region");
      }

      String[] param = new String[]{"RESOURCE_LOCALE", "RESOURCE_PROPERTIES"};
      int i = 0;
      String[] lpArray = new String[4];
      lpArray[i++] = "-RESOURCE_LOCALE";
      lpArray[i++] = language + "_" + country;
      lpArray[i++] = "-RESOURCE_PROPERTIES";
      lpArray[i++] = localePropertiesFileName;
      po = new ParameterObject(param, lpArray);
      Utility.parseAndSetParameters(param, lpArray);
      CommonUtil.setResourceBundle(localePropertiesFileName, language, country);
   }

   public static void main(String[] args) {
      UpdateManager um = new UpdateManager(args);

      try {
         initLog(um.homeDir, updateFilePath);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      if (confProductName == null) {
         String confFileLocation = UpdateManagerUtil.getHomeDirectory() + File.separator + updateFilePath;
         boolean confBoolean = readConfFile(confFileLocation);
         if (!confBoolean) {
            throw new IllegalArgumentException("Problem while reading update_conf.xml file.");
         }
      }

      if (rotateKeys) {
         rotateKeys();
      }

      if (um.cgui && patchPath != null) {
         um.invokeNewUM(patchPath);
      } else {
         fromMainBoolean = true;
         um.init();
         um.setVisible(true);
      }
   }

   private static void rotateKeys() {
      InstanceConfig newInstanceConfig = null;
      String instanceConfigPath = UpdateManagerUtil.getHomeDirectory() + File.separator + updateFilePath + File.separator + "um_instance.config";
      String oldInstanceConfigPath = UpdateManagerUtil.getHomeDirectory() + File.separator + updateFilePath + File.separator + "um_instance.config.old";
      boolean isRotated = false;

      try {
         FileUtil.moveDirectory(new File(instanceConfigPath), new File(oldInstanceConfigPath));
         newInstanceConfig = InstanceConfig.getNewInstance();
         InstanceConfig.write(instanceConfigPath, newInstanceConfig);
         isRotated = true;
      } catch (Exception var8) {
         out.log(Level.SEVERE, "Unable to rename instance config file. Hence rotation not possible. :: " + var8.getMessage(), (Throwable)var8);
         if (new File(oldInstanceConfigPath).exists() && !new File(instanceConfigPath).exists()) {
            try {
               FileUtil.moveDirectory(new File(oldInstanceConfigPath), new File(instanceConfigPath));
            } catch (IOException var7) {
               out.log(Level.SEVERE, "Unable to revert back to original state. :: " + var7.getMessage(), (Throwable)var7);
            }
         }
      }

      if (isRotated) {
         boolean isKeyStoreRotated = CertificateUtil.rotateKeyStorePassword(
            UpdateManagerUtil.getHomeDirectory() + File.separator + updateFilePath,
            instanceConfig.getKeyStorePassword(),
            newInstanceConfig.getKeyStorePassword()
         );

         try {
            if (isKeyStoreRotated) {
               FileUtil.deleteFiles(oldInstanceConfigPath);
               ProxyProperties properties = ProxyProperties.read();
               instanceConfig = newInstanceConfig;
               CryptoHelper.initialize(instanceConfig.getEncryptionKey());
               if (properties != null) {
                  ProxyProperties.write(properties);
                  out.log(Level.INFO, "Proxy re-encrypted successfully");
               }
            } else {
               FileUtil.deleteFiles(instanceConfigPath);
               FileUtil.moveDirectory(new File(oldInstanceConfigPath), new File(instanceConfigPath));
            }
         } catch (Exception var6) {
            out.log(Level.SEVERE, "Exception occurred while rotating instance config " + var6.getMessage(), (Throwable)var6);
         }
      }
   }

   public void invokeUpdate() {
      UpdateManagerCMD comm = new UpdateManagerCMD(confProductName, confSubProductName, performPreValidation);
      out.info(CommonUtil.getString("UpdateManager ProductName:") + " " + confProductName);
      out.info(CommonUtil.getString("UpdateManager ProductVersion:") + " " + confProductVersion);
      out.info(CommonUtil.getString("UpdateManager ProductContext:") + " " + confSubProductName);
      if (this.option != null) {
         UpdateManagerUtil.setAutoCloseOnSuccessfulCompletion(true);
         if (this.option.equalsIgnoreCase("i")) {
            if (this.homeDir != null && patchPath != null) {
               UpdateManagerUtil.setCMDPatchPath(patchPath);
               comm.cmdInstallProcesss(this.homeDir, this.option, patchPath, this.patchVersion);
               this.callExit();
               return;
            }
         } else if (this.option.equalsIgnoreCase("u")) {
            if (this.homeDir != null && this.patchVersion != null) {
               comm.cmdInstallProcesss(this.homeDir, this.option, patchPath, this.patchVersion, this.displayNameAsVersion);
               this.callExit();
               return;
            }
         } else {
            if (!this.option.equalsIgnoreCase("c")) {
               comm.cmdInstallProcesss(this.homeDir, this.option, patchPath, this.patchVersion);
               return;
            }

            if (this.homeDir != null && this.certPath != null) {
               comm.cmdImportCertificateProcesss(this.homeDir, this.certPath);
               this.callExit();
               return;
            }
         }
      }

      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      File contextFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "insdet.tmp");
      File revertFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "revdet.tmp");
      if (contextFile.exists()) {
         ArrayList instDetails = this.readTempFile(contextFile);
         int size = instDetails.size();

         for (int i = size; i > 0; i--) {
            String string = (String)instDetails.get(i - 1);
            StringTokenizer st = new StringTokenizer(string, ",");
            String ppmName = st.nextToken();
            ArrayList conList = new ArrayList();
            conList.add(confSubProductName);

            while (st.hasMoreTokens()) {
               conList.add(st.nextToken());
            }

            String ppmPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + ppmName;
            comm.installPatch(dirToUnzip, ppmPath, conList);
         }

         File tmpFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "insdet.tmp");
         File sumFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "smarttmp.txt");
         this.deleteFile(tmpFile);
         this.deleteFile(sumFile);
         int status = UpdateManagerUtil.getExitStatus();
         if (status == 0) {
            ConsoleOut.println("\n" + CommonUtil.getString("Patch installed successfully"));
         }

         this.callExit();
      } else if (revertFile.exists()) {
         ArrayList revDetails = this.readTempFile(revertFile);
         String ppmName = null;
         if (!revDetails.isEmpty()) {
            int size = revDetails.size();

            for (int i = 0; i < size; i++) {
               String version = (String)revDetails.get(i);
               if (version.startsWith("FP ")) {
                  version = version.substring(3);
               } else {
                  ArrayList fplist = this.getFPSDependentOnSP(version, dirToUnzip);
                  if (fplist != null) {
                     int len = fplist.size();

                     for (int k = 0; k < len; k++) {
                        comm.cmdInstallProcesss(dirToUnzip, "u", null, (String)fplist.get(k));
                     }
                  }

                  version = this.getVersionToUninstall(version, dirToUnzip);
               }

               comm.cmdInstallProcesss(dirToUnzip, "u", null, version);
            }
         }

         File revFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "revdet.tmp");
         File sumFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "smarttmp.txt");
         this.deleteFile(sumFile);
         this.deleteFile(revFile);
         this.callExit();
      } else if (isInvokedForAutoApplyOfPatches()) {
         AutoApplyPatches autoApplyPatches = new AutoApplyPatches();
         if (isInvokedFromAutoUpgrade() && patchesCompatibilityVerifier_implementationClass != null) {
            autoApplyPatches.applyPatches(null);
            out.info("UpdateManager exiting as it is invoked from AutoUpgrade");
            this.callExit();
         } else {
            try {
               if (UpdateManagerUtil.isContainerOfPatches(patchPath)) {
                  boolean success = comm.applyContainerOfPatches(patchPath);
                  out.log(Level.INFO, "Patch Apply Status : {0}.", success ? "Success" : "Failure");
                  this.callExit();
               }
            } catch (IOException var13) {
               out.log(Level.SEVERE, "Problem while checking isContainerOfPatches", (Throwable)var13);
               throw new RuntimeException(var13);
            }
         }
      } else {
         comm.commandLineInstall();
      }
   }

   private ArrayList getFPSDependentOnSP(String version, String dirToUnzip) {
      if (!version.equals("uninstallall")) {
         return null;
      } else {
         String[] strArr = getAllServicePackVersions(dirToUnzip);
         if (strArr == null) {
            return null;
         } else {
            String specsPath = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
            if (!new File(specsPath).exists()) {
               return null;
            } else {
               VersionProfile vProfile = VersionProfile.getInstance();
               vProfile.readDocument(specsPath, false, false);
               int size = strArr.length;
               ArrayList newList = new ArrayList();

               for (int j = 0; j < size; j++) {
                  String spVersion = strArr[j];
                  String[] fpVersions = vProfile.getTheFPVersions();
                  if (fpVersions == null) {
                     return null;
                  }

                  String[] trunVersionArray = new String[]{spVersion.substring(spVersion.lastIndexOf("-") + 1)};

                  for (String fpVer : fpVersions) {
                     FeatureVersionComp fvc = vProfile.getVersionCompatibility(fpVer);
                     if (fvc != null) {
                        String patchOption = fvc.getCompPatchOption();
                        String patchVersion = fvc.getCompPatchVersion();
                        if (patchOption != null && patchVersion != null) {
                           VersionChecker vChecker = new VersionChecker();
                           int opt = CommonUtil.parseOption(patchOption);
                           boolean status = vChecker.checkVersionCompatible(patchVersion, trunVersionArray, opt);
                           if (status) {
                              String dipVer = vProfile.getTheAdditionalDetail(fpVer, "DisplayName");
                              newList.add(dipVer);
                           }
                        }
                     }
                  }
               }

               return !newList.isEmpty() ? newList : null;
            }
         }
      }
   }

   private String getVersionToUninstall(String version, String dirToUnzip) {
      String[] strArr = getAllServicePackVersions(dirToUnzip);
      if (strArr == null) {
         return version;
      } else {
         String specsPath = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
         if (!new File(specsPath).exists()) {
            return null;
         } else {
            VersionProfile vProfile = VersionProfile.getInstance();
            vProfile.readDocument(specsPath, false, false);
            int len = strArr.length;
            if (version.equals("uninstallall")) {
               return this.getDisplayName(vProfile, strArr[0]);
            } else {
               for (int i = 0; i < len; i++) {
                  String ver = strArr[i];
                  if (ver.equals(version)) {
                     return this.getDisplayName(vProfile, strArr[i + 1]);
                  }
               }

               return this.getDisplayName(vProfile, strArr[len - 1]);
            }
         }
      }
   }

   private void deleteFile(File file) {
      if (file.exists()) {
         file.delete();
      }
   }

   private void callExit() {
      int status = UpdateManagerUtil.getExitStatus();
      if (status == 0) {
         if (System.getProperty("IsWebUpdate") == null) {
            System.exit(0);
         }
      } else if (System.getProperty("IsWebUpdate") == null) {
         System.exit(2);
      } else {
         UpdateManagerUtil.setTaskStatus(false);
      }
   }

   public static boolean readConfFile(String updatePath) {
      File confPath = new File(updatePath + File.separator + "update_conf.xml");
      if (!confPath.exists()) {
         ConsoleOut.println(CommonUtil.getString("UpdateManager conf file does not exists"));
         return false;
      } else {
         UpdateManagerParser parser = new UpdateManagerParser(confPath.toString());
         generalProps = parser.getGeneralProps();
         confProductName = (String)generalProps.get("ProductName");
         confProductVersion = (String)generalProps.get("ProductVersion");
         confSubProductName = (String)generalProps.get("SubProductName");
         confEdition = generalProps.getProperty("Edition");
         helpXmlFilePath = (String)generalProps.get("HelpXmlFilePath");
         registryEntriesBackUpRestore = generalProps.get("RegistryBackUpEnable") == null
            ? false
            : ((String)generalProps.get("RegistryBackUpEnable")).equalsIgnoreCase("true");
         UpdateManagerUtil.setHelpXmlFilePath(helpXmlFilePath);
         helpHtmlFilePath = (String)generalProps.get("HelpHtmlFilePath");
         UpdateManagerUtil.setHelpHtmlFilePath(helpHtmlFilePath);
         if (generalProps.getProperty("EnableUninstalltion") != null) {
            UpdateManagerUtil.setAllowUninstalltion(Boolean.valueOf(generalProps.getProperty("EnableUninstalltion")));
         } else {
            UpdateManagerUtil.setAllowUninstalltion(true);
         }

         if (!commandLineBoolean) {
            try {
               String font = (String)generalProps.get("Font");
               if (font != null) {
                  UpdateManagerUtil.setFont(new Font(font, 0, 12));
                  UpdateManagerUtil.setBoldFont(new Font(font, 1, 12));
               }
            } catch (Error var7) {
            }
         }

         if (generalProps.getProperty("Language") != null) {
            language = (String)generalProps.get("Language");
         }

         if (generalProps.getProperty("Country") != null) {
            country = (String)generalProps.get("Country");
         }

         String domain = generalProps.getProperty("Domain");
         if (domain != null && !domain.trim().isEmpty() && !domain.equalsIgnoreCase("manageengine")) {
            if (!domain.equalsIgnoreCase("intelliicu")) {
               ConsoleOut.println("The domain " + domain + " configured in update_conf.xml is unknown.");
               throw new IllegalArgumentException("The domain " + domain + " configured in update_conf.xml is unknown.");
            }

            confDomainName = domain;
         } else {
            confDomainName = "manageengine";
         }

         String lpfn = (String)generalProps.get("PropertiesFileName");
         if (lpfn != null) {
            localePropertiesFileName = lpfn;
         }

         String deploy = (String)generalProps.get("EnableDeploymentTool");
         UpdateManagerUtil.enableDeploymentTool(Boolean.valueOf(deploy));
         if (generalProps.getProperty("custom_patch_validator") != null) {
            validationClass = generalProps.getProperty("custom_patch_validator");
         }

         if (generalProps.get("AutoCloseDelayTimeInSeconds") != null) {
            UpdateManagerUtil.setAutoCloseDelayTimeInSeconds(Long.parseLong((String)generalProps.get("AutoCloseDelayTimeInSeconds")));
         }

         return true;
      }
   }

   private static Hashtable getAttributeList(Node node) {
      Hashtable attrList = new Hashtable();
      NamedNodeMap nodemap = node.getAttributes();
      int length = nodemap.getLength();
      int index = 0;

      while (index < length) {
         Node n = nodemap.item(index++);
         String attrName = n.getNodeName();
         String attrValue = n.getNodeValue();
         attrList.put(attrName, attrValue);
      }

      return attrList;
   }

   public String getCurrentPatchVersion() {
      String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String[] ver = vProfile.getTheVersions();
         if (ver != null) {
            int length = ver.length;
            return ver[length - 1];
         } else {
            return null;
         }
      }
   }

   public static String getCurrentServicePackVersion() {
      String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String[] ver = vProfile.getTheVersions();
         if (ver != null) {
            int length = ver.length;
            return ver[length - 1];
         } else {
            return null;
         }
      }
   }

   public static String getLastRevertedVersion() {
      String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String ver = vProfile.getLastRevertedVersion();
         return ver != null ? ver : null;
      }
   }

   public static String getFirstInstalledVersion() {
      String[] strArr = getAllServicePackVersions(UpdateManagerUtil.getHomeDirectory());
      if (strArr != null) {
         int len = strArr.length;
         return strArr[0];
      } else {
         return null;
      }
   }

   public String[] getInstallDetails(String productName, String productVersion, String module) {
      if (!productName.equals(confProductName)) {
         return null;
      } else if (!productVersion.equals(confProductVersion)) {
         return null;
      } else {
         String currentVersion = this.getCurrentPatchVersion();
         if (currentVersion == null) {
            return null;
         } else {
            String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
            if (!new File(specsPath).exists()) {
               return null;
            } else {
               VersionProfile vProfile = VersionProfile.getInstance();
               vProfile.readDocument(specsPath, false, false);
               String[] obj = vProfile.getTheContext(currentVersion);
               String patchName = vProfile.getTheAdditionalDetail(currentVersion, "PatchName");
               if (obj == null) {
                  return null;
               } else {
                  ArrayList contextList = new ArrayList();

                  for (int i = 0; i < obj.length; i++) {
                     contextList.add(obj[i]);
                  }

                  return this.readCurrentInfFile(contextList, module, currentVersion, patchName);
               }
            }
         }
      }
   }

   public String getProductName() {
      return confProductName;
   }

   public static String getMajorVersion(String path) {
      if (confProductVersion == null) {
         readConfFile(UpdateManagerUtil.getHomeDirectory() + File.separator + path);
      }

      int index = confProductVersion.indexOf(".");
      return index != -1 ? confProductVersion.substring(0, index) : confProductVersion;
   }

   public static String getMinorVersion(String path) {
      if (confProductVersion == null) {
         readConfFile(UpdateManagerUtil.getHomeDirectory() + File.separator + path);
      }

      int index = confProductVersion.indexOf(".");
      return index != -1 ? confProductVersion.substring(index + 1) : confProductVersion;
   }

   public static String getServicePackVersionAlone(String path) {
      String spversion = getCurrentServicePackVersion();
      return spversion == null ? null : spversion.substring(spversion.lastIndexOf("-") + 1);
   }

   public static String getProductName(String path) {
      readConfFile(UpdateManagerUtil.getHomeDirectory() + File.separator + path);
      return confProductName;
   }

   public static String getProductVersion(String path) {
      readConfFile(UpdateManagerUtil.getHomeDirectory() + File.separator + path);
      return confProductVersion;
   }

   public static boolean isRegistryBackUpEnabled(String path) {
      readConfFile(UpdateManagerUtil.getHomeDirectory() + File.separator + path);
      return registryEntriesBackUpRestore;
   }

   public String getProductVersion() {
      return confProductVersion;
   }

   public static String getSubProductName(String path) {
      readConfFile(UpdateManagerUtil.getHomeDirectory() + File.separator + path);
      return confSubProductName;
   }

   public String getSubProductName() {
      return confSubProductName;
   }

   private String[] readCurrentInfFile(ArrayList installedContext, String module, String currentVersion, String patchName) {
      String temp = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + currentVersion + File.separator + "inf.xml";
      String[] contextList = new String[]{patchName};

      try {
         XmlParser xmlParser = new XmlParser(temp);
         Hashtable hash = xmlParser.getXmlData().getContextTable();
         Object[] enum1 = hash.keySet().toArray();
         int size = enum1.length;

         for (int i = 0; i < size; i++) {
            String contextName = (String)enum1[i];
            UpdateData updateData = (UpdateData)hash.get(contextName);
            String type = updateData.getContextType();
            if (type.equals("Optional")) {
               Vector depenVec = updateData.getDependencyVector();
               if (depenVec.contains(confSubProductName) && depenVec.contains(module) && installedContext.contains(contextName)) {
                  int len = contextList.length;
                  String[] tmp = new String[len + 1];
                  System.arraycopy(contextList, 0, tmp, 0, len);
                  tmp[len] = contextName;
                  contextList = tmp;
               }
            }
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return contextList;
   }

   public int isCompatible(String productName, String productVersion, String installedVersion, String[] contexts) {
      if (!productName.equals(confProductName)) {
         this.message = CommonUtil.getString("The Service Pack is for")
            + " "
            + confProductName
            + CommonUtil.getString(". It is not compatible with the current application:")
            + productName;
         return 3;
      } else if (!productVersion.equals(confProductVersion)) {
         this.message = CommonUtil.getString("The Service Pack is for")
            + " "
            + confProductName
            + " "
            + confProductVersion
            + CommonUtil.getString(". It is not compatible with the current application:")
            + productName
            + " "
            + productVersion;
         return 3;
      } else {
         String currentVersion = this.getCurrentPatchVersion();
         String currentDisplayVersion = this.getCurrentPatchDisplayVersion();
         if (currentVersion == null && installedVersion == null) {
            this.message = CommonUtil.getString("The Service Pack is compatible with the current application");
            return 0;
         } else if (currentVersion == null && installedVersion != null) {
            this.message = installedVersion
               + " "
               + CommonUtil.getString("is installed in the current application but no Service Pack is installed in your server.");
            return 3;
         } else {
            if (currentVersion != null) {
               if (currentVersion.equals(installedVersion)) {
                  if (this.isContextCompatible(contexts, currentVersion)) {
                     this.message = CommonUtil.getString("The Service Pack is compatible with the current application.");
                     return 0;
                  }

                  return 1;
               }

               if (installedVersion == null) {
                  this.message = CommonUtil.getString("No Service Pack is installed in the current application but")
                     + " "
                     + currentDisplayVersion
                     + " "
                     + CommonUtil.getString("is installed in the server.");
                  return 2;
               }

               if (this.isVersionCompatible(installedVersion)) {
                  this.message = installedVersion
                     + " "
                     + CommonUtil.getString("is installed in the current application and")
                     + " "
                     + currentDisplayVersion
                     + " "
                     + CommonUtil.getString("is installed in the server. They are compatible.");
                  return 1;
               }

               VersionChecker vChecker = new VersionChecker();
               String currentVer = currentVersion.substring(currentVersion.lastIndexOf("-") + 1);
               String installedVer = installedVersion.substring(installedVersion.lastIndexOf("-") + 1);
               int type = vChecker.checkGreater(currentVer, installedVer);
               if (type == 0) {
                  this.message = installedVersion
                     + " "
                     + CommonUtil.getString("is installed in the current application and")
                     + " "
                     + currentDisplayVersion
                     + " "
                     + CommonUtil.getString("is installed in the server. But they are not compatible.");
                  return 2;
               }

               if (type == 1) {
                  this.message = installedVersion
                     + " "
                     + CommonUtil.getString("is installed in the current application and")
                     + " "
                     + currentDisplayVersion
                     + " "
                     + CommonUtil.getString("is installed in the server.");
                  return 3;
               }
            }

            return 3;
         }
      }
   }

   public int isCompatible(
      String productName, String productVersion, String installedVersion, String displayVersion, String[] contexts, String[] fpVersions, String[] indfpVersions
   ) {
      fpVersions = this.mergeFPVersions(fpVersions, indfpVersions);
      if (!productName.equals(confProductName)) {
         this.message = CommonUtil.getString("The Service Pack / Feature Pack is for")
            + " "
            + confProductName
            + CommonUtil.getString(". It is not compatible with the current application:")
            + productName;
         return 3;
      } else {
         String currentVersion = this.getCurrentPatchVersion();
         String currentDisplayVersion = this.getCurrentPatchDisplayVersion();
         String[] currentFPVersions = this.getFeaturePackVersions(this.homeDir);
         String[] currentIndFPVersions = this.getIndependentFeaturePackVersions(this.homeDir);
         currentFPVersions = this.mergeFPVersions(currentFPVersions, currentIndFPVersions);
         if (currentVersion == null && installedVersion == null && fpVersions == null && currentFPVersions == null) {
            this.message = CommonUtil.getString("The Service Pack/ Feature Pack is compatible with the current application");
            return 0;
         } else if (currentVersion == null && currentFPVersions == null && installedVersion != null && fpVersions == null) {
            this.message = displayVersion
               + " "
               + CommonUtil.getString("is installed in the current application but no Service Pack / Feature Pack is installed in your server.");
            return 3;
         } else if (currentVersion == null && currentFPVersions == null && installedVersion == null && fpVersions != null) {
            String formattedFPVersions = this.getFormattedFPVersions(fpVersions);
            this.message = CommonUtil.getString("\nFeature Pack:")
               + " "
               + formattedFPVersions
               + " "
               + CommonUtil.getString("\nis installed in the current application but no Service Pack / Feature Pack is installed in your server.");
            return 3;
         } else if (currentVersion == null && currentFPVersions == null && installedVersion != null && fpVersions != null) {
            String formattedFPVersions = this.getFormattedFPVersions(fpVersions);
            this.message = CommonUtil.getString("Service Pack:")
               + " "
               + displayVersion
               + CommonUtil.getString("\nFeature Pack:")
               + " "
               + formattedFPVersions
               + " "
               + CommonUtil.getString("\nis installed in the current application but no Service Pack / Feature Pack is installed in your server.");
            return 3;
         } else if (currentVersion != null) {
            if (currentVersion.equals(installedVersion)) {
               int fpState = this.getFPVersionsState(currentFPVersions, fpVersions);
               if (fpState == 0) {
                  if (this.isContextCompatible(contexts, currentVersion)) {
                     this.message = CommonUtil.getString("The Service Pack is compatible with the current application.");
                     return 0;
                  } else {
                     this.message = CommonUtil.getString("The Service Pack is not compatible with the current application.");
                     return 1;
                  }
               } else if (fpState == 2) {
                  String[] diffVersions = this.getFPVersions(currentFPVersions, fpVersions);
                  String formatString = this.getFormattedFPVersions(diffVersions);
                  this.message = CommonUtil.getString("Feature Pack(s):") + " " + formatString + " " + CommonUtil.getString("is not installed in the client.");
                  return 2;
               } else if (fpState == 3) {
                  String[] st = this.getFPVersions(fpVersions, currentFPVersions);
                  String fString = this.getFormattedFPVersions(st);
                  this.message = CommonUtil.getString("Feature Pack(s):") + " " + fString + " " + CommonUtil.getString("is not installed in the server.");
                  return 3;
               } else {
                  this.message = CommonUtil.getString("The Service Pack / Feature Pack is compatible with the current application.");
                  return 0;
               }
            } else if (installedVersion == null) {
               if (fpVersions == null) {
                  this.message = CommonUtil.getString("No Service Pack / Feature Pack is installed in the current application but")
                     + " "
                     + currentDisplayVersion
                     + " "
                     + CommonUtil.getString("is installed in the server.");
                  return 2;
               } else {
                  this.message = CommonUtil.getString("No Service Pack is installed in the current application but")
                     + " "
                     + currentDisplayVersion
                     + " "
                     + CommonUtil.getString("is installed in the server.");
                  return 2;
               }
            } else if (this.isVersionCompatible(installedVersion)) {
               this.message = displayVersion
                  + " "
                  + CommonUtil.getString("is installed in the current application and")
                  + " "
                  + currentDisplayVersion
                  + " "
                  + CommonUtil.getString("is installed in the server. They are compatible.");
               return 1;
            } else {
               String currentVer = currentVersion.substring(currentVersion.lastIndexOf("-") + 1);
               String installedVer = installedVersion.substring(installedVersion.lastIndexOf("-") + 1);
               int type = this.checkGreater(currentVersion, installedVersion);
               if (type == 0) {
                  this.message = displayVersion
                     + " "
                     + CommonUtil.getString("is installed in the current application and")
                     + " "
                     + currentDisplayVersion
                     + " "
                     + CommonUtil.getString("is installed in the server. But they are not compatible.");
                  return 2;
               } else if (type == 1) {
                  this.message = displayVersion
                     + " "
                     + CommonUtil.getString("is installed in the current application and")
                     + " "
                     + currentDisplayVersion
                     + " "
                     + CommonUtil.getString("is installed in the server.");
                  return 3;
               } else {
                  return 3;
               }
            }
         } else if (currentFPVersions != null && fpVersions == null && installedVersion == null) {
            this.message = CommonUtil.getString("No Service Pack / Feature Pack is installed in the current application but")
               + " "
               + currentFPVersions[currentFPVersions.length - 1]
               + CommonUtil.getString("is installed in the server.");
            return 2;
         } else if (installedVersion == null) {
            String[] diffVersions = this.getFPVersions(currentFPVersions, fpVersions);
            int len = diffVersions.length;
            if (len != 0) {
               String str = this.getFormattedFPVersions(diffVersions);
               this.message = CommonUtil.getString("The following Feature Pack is installed in the server\n") + str;
               return 2;
            } else {
               String[] rdiffVersions = this.getFPVersions(fpVersions, currentFPVersions);
               int rlen = rdiffVersions.length;
               if (rlen != 0) {
                  String rstr = this.getFormattedFPVersions(rdiffVersions);
                  this.message = CommonUtil.getString("The following Feature Pack is installed in the current application\n") + rstr;
                  return 3;
               } else {
                  this.message = CommonUtil.getString("The Service Pack / Feature Pack is compatible with the current application.");
                  return 0;
               }
            }
         } else {
            String[] diffVersions = this.getFPVersions(currentFPVersions, fpVersions);
            int len = diffVersions.length;
            if (len != 0) {
               String str = this.getFormattedFPVersions(diffVersions);
               this.message = CommonUtil.getString(
                  "The Service Pack "
                     + installedVersion
                     + CommonUtil.getString(
                        " is installed in the current application and no Service Pack is installed in the server. The following Feature Pack(s) is installed in the server "
                     )
                     + str
               );
               return 3;
            } else {
               this.message = CommonUtil.getString(
                  "The Service Pack "
                     + installedVersion
                     + CommonUtil.getString(" is installed in the current application and no Service Pack is installed in the server\n")
               );
               return 3;
            }
         }
      }
   }

   public int checkGreater(String currentVersion, String installedVersion) {
      String currentVer = currentVersion.substring(currentVersion.lastIndexOf("-") + 1);
      String installedVer = installedVersion.substring(installedVersion.lastIndexOf("-") + 1);
      VersionChecker vChecker = new VersionChecker();
      int type = vChecker.checkGreater(currentVer, installedVer);
      if (type != 0) {
         int installedPatchMajorVersion = this.getPatchMajorVersion(installedVersion);
         int currentPatchMajorVersion = this.getPatchMajorVersion(currentVersion);
         if (currentPatchMajorVersion > installedPatchMajorVersion) {
            type = 0;
         }
      }

      return type;
   }

   public boolean isContextCompatible(String[] contexts) {
      return this.isContextCompatible(contexts, null);
   }

   public int getPatchMajorVersion(String patchVersion) {
      int majorVersion = -1;

      try {
         String patchVersionInf = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + patchVersion + File.separator + "inf.xml";
         XmlParser xmlParser = new XmlParser(patchVersionInf);
         String version = xmlParser.getXmlData().getProductVersion();
         int index = version.indexOf(".");
         if (index != -1) {
            majorVersion = Integer.parseInt(version.substring(0, index));
         } else {
            majorVersion = Integer.parseInt(version);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return majorVersion;
   }

   public boolean isContextCompatible(String[] contexts, String currentVersion) {
      String temp = null;
      if (currentVersion == null) {
         temp = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "inf.xml";
      } else {
         temp = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + currentVersion + File.separator + "inf.xml";
      }

      String[] contextList = new String[0];

      try {
         XmlParser xmlParser = new XmlParser(temp);
         Hashtable hash = xmlParser.getXmlData().getContextTable();
         Object[] enum1 = hash.keySet().toArray();
         int size = enum1.length;

         for (int i = 0; i < size; i++) {
            String contextName = (String)enum1[i];
            UpdateData updateData = (UpdateData)hash.get(contextName);
            String type = updateData.getContextType();
            if (type.equals("Optional")) {
               Vector depenVec = updateData.getDependencyVector();
               if (depenVec.contains(confSubProductName)) {
                  int len = contexts.length;

                  for (int j = 0; j < len; j++) {
                     if (contexts[j].equals(contextName)) {
                        int leng = contextList.length;
                        String[] tmp = new String[leng + 1];
                        System.arraycopy(contextList, 0, tmp, 0, leng);
                        tmp[leng] = contextName;
                        contextList = tmp;
                     }
                  }
               }
            }
         }

         ArrayList latestVersionContext = this.getCurrentPatchContexts();

         for (String cont : contextList) {
            if (!latestVersionContext.contains(cont)) {
               this.message = CommonUtil.getString("The current application has the optional")
                  + " "
                  + cont
                  + " "
                  + CommonUtil.getString(
                     "context installed.But the server does not have this context. You must install this context in the server and then run the application."
                  );
               return false;
            }
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return true;
   }

   public boolean isVersionCompatible(String installedVersion) {
      String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile vProfile = VersionProfile.getInstance();
      vProfile.readDocument(specsPath, false, false);
      String[] ver = vProfile.getTheVersions();
      String previousVers = null;
      if (ver != null) {
         int length = ver.length;
         previousVers = ver[length - 1];
      }

      String temp = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + previousVers + File.separator + "inf.xml";
      if (!new File(temp).exists()) {
         return false;
      } else {
         try {
            XmlParser xmlParser = new XmlParser(temp);
            ArrayList list = xmlParser.getXmlData().getFeatureCompatibility();
            if (list != null && !list.isEmpty()) {
               int size = list.size();

               for (int i = 0; i < size; i++) {
                  FeatureCompInfo fpc = (FeatureCompInfo)list.get(i);
                  String pName = fpc.getProductName();
                  if (pName.equals(confProductName)) {
                     return this.productVersionCheck(fpc, installedVersion);
                  }
               }

               return false;
            } else {
               return false;
            }
         } catch (Exception var13) {
            var13.printStackTrace();
            return false;
         }
      }
   }

   private boolean productVersionCheck(FeatureCompInfo fcomp, String installedVersion) {
      Object[] obj = fcomp.getPrdVersionInfo();
      if (obj == null) {
         return false;
      } else {
         int s = obj.length;
         if (s == 0) {
            return false;
         } else {
            for (int j = 0; j < s; j++) {
               FeaturePrdVersionInfo fc = (FeaturePrdVersionInfo)obj[j];
               String pVersion = fc.getProductVersion();
               if (pVersion.equals(confProductVersion)) {
                  return this.productPatchVersionCheck(fc, installedVersion);
               }
            }

            return false;
         }
      }
   }

   private boolean productPatchVersionCheck(FeaturePrdVersionInfo fcheck, String installedVersion) {
      FeatureVersionComp fvc = fcheck.getFeatureVersionComp();
      if (fvc == null) {
         return false;
      } else {
         String patchVersion = fvc.getCompPatchVersion();
         String patchOption = fvc.getCompPatchOption();
         if (patchVersion != null && patchOption != null) {
            boolean notPresent = true;
            VersionChecker vChecker = new VersionChecker();
            String installVersion = installedVersion.substring(installedVersion.lastIndexOf("-") + 1);
            String[] instVer = new String[]{installVersion};
            int opt = CommonUtil.parseOption(patchOption);
            boolean bool = vChecker.checkVersionCompatible(patchVersion, instVer, opt);
            if (bool) {
               return true;
            }
         }

         return false;
      }
   }

   public ArrayList getCurrentPatchContexts() {
      String currentVersion = this.getCurrentPatchVersion();
      if (currentVersion == null) {
         return null;
      } else {
         String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
         if (!new File(specsPath).exists()) {
            return null;
         } else {
            VersionProfile vProfile = VersionProfile.getInstance();
            vProfile.readDocument(specsPath, false, false);
            String[] obj = vProfile.getTheContext(currentVersion);
            if (obj == null) {
               return null;
            } else {
               ArrayList contextList = new ArrayList();

               for (int i = 0; i < obj.length; i++) {
                  String cont = obj[i];
                  if (!cont.equals(confSubProductName)) {
                     contextList.add(cont);
                  }
               }

               return contextList;
            }
         }
      }
   }

   public String getPatchFileName(String currentVersion) {
      String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         return vProfile.getTheAdditionalDetail(currentVersion, "PatchName");
      }
   }

   public String getPatchFilePath(String productName, String productVersion) {
      if (!productName.equals(confProductName)) {
         return null;
      } else if (!productVersion.equals(confProductVersion)) {
         return null;
      } else {
         String patchVersion = this.getCurrentPatchVersion();
         String ppmName = this.getPatchFileName(patchVersion);
         return UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + ppmName;
      }
   }

   public ArrayList readTempFile(File f) {
      ArrayList list = new ArrayList();

      try {
         InputStreamReader finp = new InputStreamReader(new FileInputStream(f));
         BufferedReader lData = new BufferedReader(finp);

         String dataBuffer;
         while ((dataBuffer = lData.readLine()) != null) {
            if (!dataBuffer.trim().equals("")) {
               String string = dataBuffer.trim();
               list.add(string);
            }
         }

         finp.close();
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return list;
   }

   public String getModuleName(String productName, String productVersion) {
      if (!productName.equals(confProductName)) {
         return null;
      } else {
         return !productVersion.equals(confProductVersion) ? null : confSubProductName;
      }
   }

   public String getMessage() {
      return this.message;
   }

   private boolean displayPPMInfo(String fileName) {
      String productName = null;
      String productVersion = null;
      String patchVersion = null;
      String patchDescription = null;
      ZipFile zipFile = null;

      boolean inps;
      try {
         File pFile = new File(fileName);
         if (!pFile.exists()) {
            ConsoleOut.println("The specified file does not exist.");
            return false;
         }

         zipFile = new ZipFile(fileName);
         Enumeration entries = zipFile.entries();
         ZipEntry zEntry = zipFile.getEntry("inf.xml");
         if (zEntry != null) {
            InputStream inpsx = zipFile.getInputStream(zEntry);
            XmlParser xmlParser = new XmlParser(inpsx);
            Hashtable contextTable = xmlParser.getXmlData().getContextTable();
            Enumeration enum1 = contextTable.keys();
            productName = xmlParser.getXmlData().getProductName();
            ConsoleOut.println("The Product Name is \t: " + productName);
            productVersion = xmlParser.getXmlData().getProductVersion();
            ConsoleOut.println("The Product Version is \t: " + productVersion);
            patchVersion = xmlParser.getXmlData().getPatchVersion();
            ConsoleOut.println("The Patch Version is \t: " + patchVersion);
            patchDescription = xmlParser.getXmlData().getPatchDescription();
            ConsoleOut.println("The Patch Description is: " + patchDescription);
            return true;
         }

         ConsoleOut.println("The format of the specified file is not supported.");
         inps = false;
      } catch (Exception var24) {
         ConsoleOut.println("The format of the specified file is not supported.");
         return false;
      } finally {
         try {
            if (zipFile != null) {
               zipFile.close();
            }
         } catch (IOException var23) {
            out.log(Level.SEVERE, var23.getMessage(), (Throwable)var23);
         }
      }

      return inps;
   }

   private String[] mergeFPVersions(String[] fpVersions, String[] indfpVersions) {
      if (indfpVersions != null) {
         if (fpVersions == null) {
            fpVersions = indfpVersions;
         } else {
            int inLen = indfpVersions.length;

            for (int g = 0; g < inLen; g++) {
               int leng = fpVersions.length;
               String[] tmp = new String[leng + 1];
               System.arraycopy(fpVersions, 0, tmp, 0, leng);
               tmp[leng] = indfpVersions[g];
               fpVersions = tmp;
            }
         }
      }

      return fpVersions;
   }

   public ArrayList getPPMDetails(
      String productName, String productVersion, String patchVersion, String module, String[] fpVersions, String[] indfpVersions, int status
   ) {
      fpVersions = this.mergeFPVersions(fpVersions, indfpVersions);
      if (!productName.equals(confProductName)) {
         return null;
      } else {
         String currentVersion = patchVersion;
         String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
         String[] spVersions = null;
         String[] curfpVersions = null;
         VersionProfile vProfile = null;
         if (status == 3) {
            if (new File(specsPath).exists()) {
               vProfile = VersionProfile.getInstance();
               vProfile.readDocument(specsPath, false, false);
               spVersions = vProfile.getTheVersions();
               curfpVersions = vProfile.getTheFPVersions();
            }

            String[] currentFPVersions = this.getFeaturePackVersions(this.homeDir);
            String[] currentIndFPVersions = this.getIndependentFeaturePackVersions(this.homeDir);
            currentFPVersions = this.mergeFPVersions(currentFPVersions, currentIndFPVersions);
            String currentSP = getCurrentServicePackVersion();
            return this.getVersionsToUninstall(currentSP, spVersions, currentFPVersions, patchVersion, fpVersions);
         } else if (!new File(specsPath).exists()) {
            return null;
         } else {
            vProfile = VersionProfile.getInstance();
            vProfile.readDocument(specsPath, false, false);
            spVersions = vProfile.getTheVersions();
            curfpVersions = vProfile.getTheFPVersions();
            if (spVersions == null && curfpVersions == null) {
               return null;
            } else {
               if (curfpVersions != null) {
                  String[] modArray = null;
                  int leng = curfpVersions.length;
                  int inc = 0;
                  modArray = new String[leng * 2];

                  for (int l = 0; l < leng; l++) {
                     String vers = curfpVersions[l];
                     String dispVer = vProfile.getTheAdditionalDetail(vers, "DisplayName");
                     modArray[inc] = vers;
                     modArray[inc + 1] = dispVer;
                     inc += 2;
                  }

                  curfpVersions = modArray;
               }

               ArrayList versionList = new ArrayList();
               if (spVersions != null) {
                  int size = spVersions.length;

                  for (int i = size; i > 0; i--) {
                     String version = spVersions[i - 1];
                     String contentType = vProfile.getTheAdditionalDetail(version, "ContentType");
                     if (contentType == null || contentType.equals("")) {
                        contentType = "Consolidated";
                     }

                     String patchName = vProfile.getTheAdditionalDetail(version, "PatchName");
                     String[] obj = vProfile.getTheContext(version);
                     ArrayList contextList = new ArrayList();

                     for (int j = 0; j < obj.length; j++) {
                        contextList.add(obj[j]);
                     }

                     String[] versionInfo = this.readCurrentInfFile(contextList, module, version, patchName);
                     if (currentVersion != null && version.equals(currentVersion)) {
                        if (!contentType.equalsIgnoreCase("Consolidated")) {
                           int csize = spVersions.length;

                           for (int k = csize; k > 0; k--) {
                              String cversion = spVersions[k - 1];
                              String ct = vProfile.getTheAdditionalDetail(cversion, "ContentType");
                              if (ct == null || ct.equals("")) {
                                 ct = "Consolidated";
                              }

                              if (ct.equalsIgnoreCase("Consolidated")) {
                                 version = cversion;
                                 break;
                              }
                           }
                        }

                        if (curfpVersions != null) {
                           versionList = this.getFPDetails(vProfile, version, versionList, module, fpVersions);
                        }
                        break;
                     }

                     if (contentType.equalsIgnoreCase("Consolidated")) {
                        versionList = this.getFPDetails(vProfile, version, versionList, module, fpVersions);
                        versionList.add(versionInfo);
                        versionList = this.checkForNC(vProfile, currentVersion, versionList, module);
                        break;
                     }

                     versionList = this.getFPDetails(vProfile, version, versionList, module, fpVersions);
                     versionList.add(versionInfo);
                  }

                  String[] indFP = this.getIndependentFeaturePackVersions(this.homeDir);
                  if (indFP != null) {
                     String[] indepFP = null;
                     if (indfpVersions != null) {
                        indepFP = this.getFPVersions(indFP, indfpVersions);
                     } else {
                        indepFP = indFP;
                     }

                     int siz = indepFP.length;

                     for (int i = 0; i < siz; i += 2) {
                        String ver = indepFP[i];
                        boolean bool = this.isHigherVersionFPPresent(ver, curfpVersions);
                        if (!bool) {
                           String patchName = vProfile.getTheAdditionalDetail(ver, "PatchName");
                           String[] obj = vProfile.getTheContext(ver);
                           ArrayList contextList = new ArrayList();

                           for (int j = 0; j < obj.length; j++) {
                              contextList.add(obj[j]);
                           }

                           String[] versionInfox = this.readCurrentInfFile(contextList, module, ver, patchName);
                           versionList.add(versionInfox);
                        }
                     }
                  }
               } else if (curfpVersions != null) {
                  versionList = this.getFPsToDownload(curfpVersions, fpVersions, vProfile, versionList, module);
               }

               return versionList;
            }
         }
      }
   }

   private boolean isHigherVersionFPPresent(String version, String[] curfpVersions) {
      boolean isPresent = false;
      String fpName = getFeaturePackInfo(UpdateManagerUtil.getHomeDirectory(), version, "FeatureName");

      for (int l = 0; l < curfpVersions.length; l += 2) {
         String vers = curfpVersions[l];
         String name = getFeaturePackInfo(UpdateManagerUtil.getHomeDirectory(), vers, "FeatureName");
         if (name.equals(fpName)) {
            VersionChecker vChecker = new VersionChecker();
            String first = version.substring(version.lastIndexOf("-") + 1);
            String second = vers.substring(vers.lastIndexOf("-") + 1);
            if (!first.equals(second)) {
               int type = vChecker.checkGreater(first, second);
               if (type == 1) {
                  isPresent = true;
               }
            }
         }
      }

      return isPresent;
   }

   private ArrayList getVersionsToUninstall(
      String currentSP, String[] currentSPVersions, String[] currentFPVersions, String remoteSPVersion, String[] remoteFPVersions
   ) {
      ArrayList list = new ArrayList();
      if (currentSP == null) {
         if (remoteSPVersion != null) {
            list = this.getVersionList(remoteFPVersions, currentFPVersions, list);
            list.add("uninstallall");
         } else {
            list = this.getVersionList(remoteFPVersions, currentFPVersions, list);
         }

         return list;
      } else {
         if (currentSP.equals(remoteSPVersion)) {
            list = this.getVersionList(remoteFPVersions, currentFPVersions, list);
         } else {
            list = this.getVersionList(remoteFPVersions, currentFPVersions, list);
            list.add(currentSP);
         }

         return list;
      }
   }

   private ArrayList getVersionList(String[] remoteFPVersions, String[] currentFPVersions, ArrayList list) {
      String[] fpVers = this.getFPVersions(remoteFPVersions, currentFPVersions);
      if (fpVers != null) {
         for (int k = 0; k < fpVers.length; k += 2) {
            list.add("FP " + fpVers[k + 1]);
         }
      }

      return list;
   }

   private ArrayList getFPsToDownload(String[] curfpVersions, String[] fpVersions, VersionProfile vProfile, ArrayList versionList, String module) {
      if (fpVersions != null) {
         curfpVersions = this.getFPVersions(curfpVersions, fpVersions);
      }

      int len = curfpVersions.length;

      for (int j = len; j > 0; j -= 2) {
         String fpv = curfpVersions[j - 2];
         String[] fobj = vProfile.getTheContext(fpv);
         ArrayList fpContextList = new ArrayList();

         for (int l = 0; l < fobj.length; l++) {
            fpContextList.add(fobj[l]);
         }

         String fpPatchName = vProfile.getTheAdditionalDetail(fpv, "PatchName");
         String[] fpVersionInfo = this.readCurrentInfFile(fpContextList, module, fpv, fpPatchName);
         versionList.add(fpVersionInfo);
      }

      return versionList;
   }

   private ArrayList getFPDetails(VersionProfile vProfile, String spVersion, ArrayList versionList, String module, String[] remotefpVersions) {
      String[] fpVersions = vProfile.getTheFPVersions();
      if (fpVersions == null) {
         return versionList;
      } else {
         String[] trunVersionArray = new String[]{spVersion.substring(spVersion.lastIndexOf("-") + 1)};
         int len = fpVersions.length;
         ArrayList newList = new ArrayList();

         for (int i = 0; i < len; i++) {
            String fpVer = fpVersions[i];
            boolean isPresent = this.isVersionPresent(remotefpVersions, fpVer);
            if (!isPresent) {
               FeatureVersionComp fvc = vProfile.getVersionCompatibility(fpVer);
               if (fvc != null) {
                  String patchOption = fvc.getCompPatchOption();
                  String patchVersion = fvc.getCompPatchVersion();
                  if (patchOption != null && patchVersion != null) {
                     VersionChecker vChecker = new VersionChecker();
                     int opt = CommonUtil.parseOption(patchOption);
                     boolean status = vChecker.checkVersionCompatible(patchVersion, trunVersionArray, opt);
                     if (status) {
                        String patchName = vProfile.getTheAdditionalDetail(fpVer, "PatchName");
                        String[] obj = vProfile.getTheContext(fpVer);
                        ArrayList contextList = new ArrayList();

                        for (int j = 0; j < obj.length; j++) {
                           contextList.add(obj[j]);
                        }

                        String[] versionInfo = this.readCurrentInfFile(contextList, module, fpVer, patchName);
                        newList.add(versionInfo);
                     }
                  }
               }
            }
         }

         if (!newList.isEmpty()) {
            int s = newList.size();

            for (int k = s; k > 0; k--) {
               versionList.add(newList.get(k - 1));
            }
         }

         return versionList;
      }
   }

   private ArrayList checkForNC(VersionProfile vProfile, String currentVersion, ArrayList versionList, String module) {
      if (currentVersion == null) {
         return versionList;
      } else {
         String[] spVersions = vProfile.getTheVersions();
         int size = spVersions.length;
         int index = 0;

         for (int j = 0; j < size; j++) {
            String version = spVersions[j];
            if (version.equals(currentVersion)) {
               index = j;
               break;
            }
         }

         ArrayList newList = new ArrayList();

         for (int i = index + 1; i < size; i++) {
            String version = spVersions[i];
            String contentType = vProfile.getTheAdditionalDetail(version, "ContentType");
            if (contentType.equalsIgnoreCase("Non-Consolidated")) {
               String patchName = vProfile.getTheAdditionalDetail(version, "PatchName");
               String[] obj = vProfile.getTheContext(version);
               ArrayList contextList = new ArrayList();

               for (int jx = 0; jx < obj.length; jx++) {
                  contextList.add(obj[jx]);
               }

               String[] versionInfo = this.readCurrentInfFile(contextList, module, version, patchName);
               newList.add(versionInfo);
            } else if (contentType.equalsIgnoreCase("Consolidated")) {
               break;
            }
         }

         if (!newList.isEmpty()) {
            int s = newList.size();

            for (int k = s; k > 0; k--) {
               versionList.add(newList.get(k - 1));
            }
         }

         return versionList;
      }
   }

   public String getVersionToRevert(String ppmName) {
      String installDir = UpdateManagerUtil.getHomeDirectory();
      String specsPath = installDir + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile vProfile = VersionProfile.getInstance();
      vProfile.readDocument(specsPath, false, false);
      String spVersion = null;
      String[] vect = vProfile.getTheVersions();
      if (vect == null) {
         return null;
      } else {
         int len = vect.length;

         for (int l = 0; l < len; l++) {
            String oriversion = vect[l];
            String dName = vProfile.getTheAdditionalDetail(oriversion, "PatchName");
            if (ppmName == null) {
               spVersion = this.getDisplayName(vProfile, oriversion);
               break;
            }

            if (dName.equals(ppmName)) {
               spVersion = vect[l + 1];
               spVersion = this.getDisplayName(vProfile, spVersion);
               break;
            }
         }

         return spVersion;
      }
   }

   private String getDisplayName(VersionProfile vProfile, String spVersion) {
      String dispName = vProfile.getTheAdditionalDetail(spVersion, "DisplayName");
      if (dispName != null && !dispName.trim().equals("")) {
         spVersion = dispName;
      }

      return spVersion;
   }

   public static String[] getAllServicePackVersions(String home) {
      String specsPath = home + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String[] ver = vProfile.getTheVersions();
         return ver != null ? ver : null;
      }
   }

   public static String[] getAllFeaturePackVersions(String home) {
      String specsPath = home + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String[] ver = vProfile.getTheFPVersions();
         return ver != null ? ver : null;
      }
   }

   public static String getCurrentFeaturePackVersion(String home) {
      String specsPath = home + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String[] ver = vProfile.getTheFPVersions();
         if (ver != null) {
            int length = ver.length;
            return ver[length - 1];
         } else {
            return null;
         }
      }
   }

   public static String getFeaturePackInfo(String home, String versionName, String key) {
      String specsPath = home + File.separator + "Patch" + File.separator + "specs.xml";
      File specFile = new File(specsPath);
      if (!specFile.exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         return vProfile.getTheAdditionalDetail(versionName, key);
      }
   }

   public String getCurrentPatchDisplayVersion() {
      String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String[] ver = vProfile.getTheVersions();
         if (ver != null) {
            int length = ver.length;
            String spVersion = ver[length - 1];
            return this.getDisplayName(vProfile, spVersion);
         } else {
            return null;
         }
      }
   }

   public static Properties getCurrentPatchGeneralProperties(String home) {
      Properties props = null;
      String infPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "inf.xml";
      if (!new File(infPath).exists()) {
         return null;
      } else {
         try {
            XmlParser xmlParser = new XmlParser(infPath);
            return xmlParser.getXmlData().getGeneralProps();
         } catch (Exception var4) {
            return null;
         }
      }
   }

   public static Properties getPatchGeneralProperties(String home, String versionName) {
      Properties props = null;
      String infPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + versionName + File.separator + "inf.xml";
      if (!new File(infPath).exists()) {
         return null;
      } else {
         try {
            XmlParser xmlParser = new XmlParser(infPath);
            return xmlParser.getXmlData().getGeneralProps();
         } catch (Exception var5) {
            return null;
         }
      }
   }

   public String[] getFeaturePackVersions(String home) {
      String specsPath = home + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         String latestSP = null;
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String[] ver = vProfile.getTheVersions();
         if (ver != null) {
            int length = ver.length;
            latestSP = ver[length - 1];
         }

         String contentType = vProfile.getTheAdditionalDetail(latestSP, "ContentType");
         if (contentType == null || contentType.equals("")) {
            contentType = "Consolidated";
         }

         if (!contentType.equalsIgnoreCase("Consolidated")) {
            int csize = ver.length;

            for (int k = csize; k > 0; k--) {
               String cversion = ver[k - 1];
               String ct = vProfile.getTheAdditionalDetail(cversion, "ContentType");
               if (ct == null || ct.equals("")) {
                  ct = "Consolidated";
               }

               if (ct.equalsIgnoreCase("Consolidated")) {
                  latestSP = cversion;
                  break;
               }
            }
         }

         String[] fpVersions = vProfile.getTheFPVersions();
         if (latestSP == null && fpVersions == null) {
            return null;
         } else {
            ArrayList fpList = new ArrayList();
            if (latestSP != null && fpVersions != null) {
               String[] trunVersionArray = new String[]{latestSP.substring(latestSP.lastIndexOf("-") + 1)};

               for (String fpVer : fpVersions) {
                  FeatureVersionComp fvc = vProfile.getVersionCompatibility(fpVer);
                  if (fvc != null) {
                     String patchOption = fvc.getCompPatchOption();
                     String patchVersion = fvc.getCompPatchVersion();
                     if (patchOption != null && patchVersion != null) {
                        VersionChecker vChecker = new VersionChecker();
                        int opt = CommonUtil.parseOption(patchOption);
                        boolean status = vChecker.checkVersionCompatible(patchVersion, trunVersionArray, opt);
                        if (status) {
                           String displayName = vProfile.getTheAdditionalDetail(fpVer, "DisplayName");
                           fpList.add(fpVer);
                           fpList.add(displayName);
                        }
                     }
                  }
               }

               if (fpList.isEmpty()) {
                  return null;
               } else {
                  int size = fpList.size();
                  String[] arr = new String[size];

                  for (int j = 0; j < size; j++) {
                     arr[j] = (String)fpList.get(j);
                  }

                  return arr;
               }
            } else {
               return null;
            }
         }
      }
   }

   private String getFormattedFPVersions(String[] fpVersions) {
      int len = fpVersions.length;
      StringBuffer buf = new StringBuffer();

      for (int i = 0; i < len; i += 2) {
         buf.append(fpVersions[i + 1]);
         if (i + 2 != len) {
            buf.append(",");
         }
      }

      return buf.toString();
   }

   public String[] getIndependentFeaturePackVersions(String home) {
      ArrayList fpList = new ArrayList();
      String specsPath = home + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsPath).exists()) {
         return null;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String[] fpVersions = vProfile.getTheFPVersions();
         if (fpVersions == null) {
            return null;
         } else {
            for (String fpVer : fpVersions) {
               String displayName = vProfile.getTheAdditionalDetail(fpVer, "DisplayName");
               FeatureVersionComp fvc = vProfile.getVersionCompatibility(fpVer);
               if (fvc == null) {
                  fpList.add(fpVer);
                  fpList.add(displayName);
               } else {
                  String patchOption = fvc.getCompPatchOption();
                  String patchVersion = fvc.getCompPatchVersion();
                  if (patchOption == null || patchVersion == null) {
                     fpList.add(fpVer);
                     fpList.add(displayName);
                  }
               }
            }

            if (fpList.isEmpty()) {
               return null;
            } else {
               int size = fpList.size();
               String[] arr = new String[size];

               for (int j = 0; j < size; j++) {
                  arr[j] = (String)fpList.get(j);
               }

               return arr;
            }
         }
      }
   }

   private int getFPVersionsState(String[] currentVersions, String[] fpVersions) {
      if (currentVersions == null && fpVersions == null) {
         return 0;
      } else if (currentVersions == null && fpVersions != null) {
         return 3;
      } else {
         String[] diffVersions = this.getFPVersions(currentVersions, fpVersions);
         diffVersions = this.getTheDifference(diffVersions);
         int len = diffVersions.length;
         if (len == 0) {
            String[] rdiffVersions = this.getFPVersions(fpVersions, currentVersions);
            int rlen = rdiffVersions.length;
            return rlen != 0 ? 3 : 0;
         } else if (len != 0) {
            return 2;
         } else {
            return currentVersions.length < fpVersions.length ? 3 : 0;
         }
      }
   }

   private String[] getTheDifference(String[] diffVersions) {
      String[] diffArray = new String[0];
      String[] indepFP = diffVersions;
      VersionProfile vProfile = VersionProfile.getInstance();
      String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
      vProfile.readDocument(specsPath, false, false);
      String[] curfpVersions = vProfile.getTheFPVersions();
      if (curfpVersions != null) {
         String[] modArray = null;
         int leng = curfpVersions.length;
         int inc = 0;
         modArray = new String[leng * 2];

         for (int l = 0; l < leng; l++) {
            String vers = curfpVersions[l];
            String dispVer = vProfile.getTheAdditionalDetail(vers, "DisplayName");
            modArray[inc] = vers;
            modArray[inc + 1] = dispVer;
            inc += 2;
         }

         curfpVersions = modArray;
      }

      if (diffVersions != null) {
         int siz = diffVersions.length;

         for (int i = 0; i < siz; i += 2) {
            String ver = indepFP[i];
            boolean bool = this.isHigherVersionFPPresent(ver, curfpVersions);
            if (!bool) {
               int leng = diffArray.length;
               String[] tmp = new String[leng + 2];
               System.arraycopy(diffArray, 0, tmp, 0, leng);
               tmp[leng] = indepFP[i];
               tmp[leng + 1] = indepFP[i + 1];
               diffArray = tmp;
            }
         }
      }

      return diffArray;
   }

   private String[] getFPVersions(String[] currentVersions, String[] fpVersions) {
      String[] diffArray = new String[0];
      if (currentVersions == null) {
         return diffArray;
      } else {
         int len = currentVersions.length;

         for (int i = 0; i < len; i += 2) {
            String currVer = currentVersions[i];
            boolean isPresent = this.isVersionPresent(fpVersions, currVer);
            if (!isPresent) {
               int leng = diffArray.length;
               String[] tmp = new String[leng + 2];
               System.arraycopy(diffArray, 0, tmp, 0, leng);
               tmp[leng] = currentVersions[i];
               tmp[leng + 1] = currentVersions[i + 1];
               diffArray = tmp;
            }
         }

         return diffArray;
      }
   }

   private boolean isVersionPresent(String[] fpVersions, String version) {
      if (fpVersions == null) {
         return false;
      } else {
         int len = fpVersions.length;

         for (int i = 0; i < len; i += 2) {
            String ver = fpVersions[i];
            if (ver.equals(version)) {
               return true;
            }
         }

         return false;
      }
   }

   public static void initLog(String homeDir, String updateConfPath) throws Exception {
      if (System.getProperty("log.enabled", "false").equals("false")) {
         UpdateManagerParser logParse = new UpdateManagerParser(homeDir + File.separator + updateConfPath + File.separator + "update_conf.xml");
         Properties logFileProp = logParse.getGeneralProps();
         String logFilePath = homeDir + File.separator + "logs";
         String level = "INFO";
         String maxLimit = "10000000";
         String fileCount = "10";
         String fileName = "updatemanagerlog%g.txt";
         String logFile = null;
         String formatterClass = "com.adventnet.tools.update.installer.log.LogFormatter";
         if (logFileProp.getProperty("LogsDirectory") != null) {
            logFilePath = homeDir + File.separator + logFileProp.getProperty("LogsDirectory");
         }

         new File(logFilePath).mkdirs();
         if (logFileProp.getProperty("FileName") != null) {
            fileName = logFileProp.getProperty("FileName");
            if (fileName.equals("updatemgrlog.txt")) {
               fileName = "updatemanagerlog%g.txt";
            }
         }

         if (logFile == null) {
            logFile = logFilePath + File.separator + fileName;
         }

         if (logFileProp.getProperty("Level") != null) {
            level = logFileProp.getProperty("Level");
         }

         if (logFileProp.getProperty("MaxLimit") != null) {
            maxLimit = logFileProp.getProperty("MaxLimit");
         }

         if (logFileProp.getProperty("FileCount") != null) {
            fileCount = logFileProp.getProperty("FileCount");
         }

         if (logFileProp.getProperty("FormtterClass") != null) {
            formatterClass = logFileProp.getProperty("FormtterClass");
         }

         Properties props = new Properties();
         props.setProperty("handlers", "java.util.logging.FileHandler");
         props.setProperty(".level", level);
         props.setProperty("java.util.logging.FileHandler.pattern", logFile);
         props.setProperty("java.util.logging.FileHandler.limit", maxLimit);
         props.setProperty("java.util.logging.FileHandler.count", fileCount);
         props.setProperty("java.util.logging.FileHandler.formatter", formatterClass);
         FileOutputStream fos = null;
         InputStream in = null;

         try {
            fos = new FileOutputStream(logFilePath + File.separator + "upmgrlog.props");
            props.store(fos, "Logger for UpdateManager");
            in = new FileInputStream(logFilePath + File.separator + "upmgrlog.props");
            LogManager.getLogManager().readConfiguration(in);
            out.log(Level.INFO, "\n\n");
         } finally {
            if (in != null) {
               in.close();
            }

            if (fos != null) {
               fos.close();
            }

            System.setProperty("log.enabled", "true");
         }
      }

      System.setOut(new UpdateManager.DummyLogger(true));
      System.setErr(new UpdateManager.DummyLogger(false));
   }

   public static String getUpdateConfPath() {
      return updateFilePath;
   }

   public static String getValidatorClass() {
      readConfFile(UpdateManagerUtil.getHomeDirectory() + File.separator + updateFilePath);
      return validationClass;
   }

   public static void displayMessage(String dispmessage, String popUpTile, int messageType) {
      if (commandLineBoolean) {
         ConsoleOut.println(dispmessage);
      } else {
         JOptionPane.showMessageDialog(UpdateManagerUtil.getParent(), CommonUtil.getString(dispmessage), CommonUtil.getString(popUpTile), messageType);
      }
   }

   public static boolean isGUI() {
      return !commandLineBoolean;
   }

   public static void setProductStats(String key, String value) {
      productStats.put(key, value);
   }

   public static String getProductStat(String key) {
      return productStats != null && productStats.get(key) != null ? productStats.get(key) : null;
   }

   public static Hashtable<String, String> getProductStats() {
      return productStats;
   }

   public static void clearProductStats() {
      if (productStats != null) {
         productStats.clear();
      }
   }

   public static void removeProductStat(String key) {
      if (productStats != null && productStats.get(key) != null) {
         productStats.remove(key);
      }
   }

   public static String getUpdateConfProperty(String key) {
      String updateConfPath = getUpdateConfPath();
      if (System.getProperty("server.home") != null) {
         updateConfPath = System.getProperty("server.home") + File.separator + getUpdateConfPath();
      }

      readConfFile(updateConfPath);
      return generalProps != null && generalProps.getProperty(key) != null ? generalProps.getProperty(key) : null;
   }

   protected static String getAlreadyCompletedPrePostClassName() {
      return alreadyCompletedPrePostClassName;
   }

   public static void cleanupUnWantedInfo() {
      if (alreadyCompletedPrePostClassName != null) {
         alreadyCompletedPrePostClassName = null;
      }

      if (!performPreValidation) {
         performPreValidation = true;
      }
   }

   public static int getSuccessfullyAppliedPatchesCount() {
      return alreadyAppliedPatchesCount > 0 ? alreadyAppliedPatchesCount + successfullyAppliedPatchesCount : successfullyAppliedPatchesCount;
   }

   public static boolean isInvokedForAutoApplyOfPatches() {
      return isInvokedForAutoApplyOfPatches;
   }

   public static boolean isInvokedFromAutoUpgrade() {
      return isInvokedFromAutoUpgrade;
   }

   public static String patchesCompatibilityVerifierImplementationClass() {
      return patchesCompatibilityVerifier_implementationClass;
   }

   public static InstanceConfig getInstanceConfig() {
      if (instanceConfig == null) {
         throw new IllegalStateException("Instance Config is not initialized");
      } else {
         return instanceConfig;
      }
   }

   static boolean isPreValidationRequired() {
      return performPreValidation;
   }

   public static void setIsInvokedFromAutoApplyOfPatches(boolean value) {
      isInvokedForAutoApplyOfPatches = value;
   }

   public static int getAlreadyAppliedPatchesCount() {
      return alreadyAppliedPatchesCount;
   }

   public static void incrementSuccessfullyAppliedPatchesCount() {
      successfullyAppliedPatchesCount++;
   }

   public static boolean isPatchAppliedSuccessfully(Path patchFilePath) {
      XmlData infXmlData = UpdateManagerUtil.getInfXmlData(patchFilePath.toString());
      ArrayList contexts = new ArrayList();
      Hashtable contextTable = infXmlData.getContextTable();
      Enumeration keys = contextTable.keys();

      while (keys.hasMoreElements()) {
         if (keys.nextElement().equals("NoContext")) {
            contexts.add("NoContext");
         }
      }

      if (contexts.isEmpty()) {
         contexts.add(confSubProductName);
      }

      ApplyPatch applyPatch = new ApplyPatch(contexts, UpdateManagerUtil.getHomeDirectory(), infXmlData.getPatchVersion(), null, isGUI(), null);
      return applyPatch.isPatchAlreadyInstalled();
   }

   public static String getPatchPath() {
      return patchPath;
   }

   public static void setPatchPath(String patchPath) {
      UpdateManager.patchPath = patchPath;
   }

   static void readInstanceConfig() {
      try {
         String instanceConfigPath = UpdateManagerUtil.getHomeDirectory() + File.separator + updateFilePath + File.separator + "um_instance.config";
         instanceConfig = UpdateManagerUtil.getInstanceConfig(instanceConfigPath);
      } catch (Exception var1) {
         out.log(Level.SEVERE, "Problem while reading/generating instance config : " + var1.getMessage(), (Throwable)var1);
      }
   }

   public static String getReadmeVersion() {
      return readmeVersion != null ? readmeVersion : getProductVersion(Paths.get(updateFilePath).toString());
   }

   public static void setReadmeVersion(String readmeVersion) {
      if (UpdateManager.readmeVersion == null && readmeVersion != null) {
         if (!isReadMePropsExists()) {
            UpdateManager.readmeVersion = readmeVersion;
         } else {
            out.info("ReadMe version already set, so loading already set version");
            UpdateManager.readmeVersion = getReadMeProp("productVersion");
         }
      }
   }

   public static String getReadmeEdition() {
      return readmeEdition != null ? readmeEdition : getEdition(Paths.get(updateFilePath).toString());
   }

   public static void setReadmeEdition(String readmeEdition) {
      if (UpdateManager.readmeEdition == null && readmeEdition != null) {
         if (!isReadMePropsExists()) {
            UpdateManager.readmeEdition = readmeEdition;
         } else {
            out.info("ReadMe Edition already set, so loading already set Edition");
            UpdateManager.readmeEdition = getReadMeProp("edition");
         }
      }
   }

   public static String getReadmeLanguage() {
      return getLanguage() == null ? System.getProperty("user.language") : getLanguage();
   }

   public static String getEdition(String path) {
      readConfFile(UpdateManagerUtil.getHomeDirectory() + File.separator + path);
      return confEdition;
   }

   private static boolean isReadMePropsExists() {
      return Files.exists(getReadMePropFile());
   }

   private static String getReadMeProp(String key) {
      String patchVersion = "";
      if (patchPath != null && !patchPath.isEmpty()) {
         patchVersion = UpdateManagerUtil.getInfXmlData(patchPath).getPatchVersion();
      }

      File readMeProp = Paths.get(UpdateManagerUtil.getHomeDirectory(), "Patch", patchVersion, "readMeVersion.props").toFile();
      if (readMeProp.exists()) {
         try (FileInputStream fis = new FileInputStream(readMeProp)) {
            Properties readmeProps = new Properties();
            readmeProps.load(fis);
            return readmeProps.getProperty(key);
         } catch (Exception var18) {
            out.log(Level.WARNING, var18.getMessage(), (Throwable)var18);
         }
      }

      return "";
   }

   private boolean isKeyStoreLoadingFailedInFIPS() {
      boolean isFIPS = new SecureRandom().getProvider().getName().equals("BCFIPS");
      if (isFIPS) {
         Path keystorePath = Paths.get(UpdateManagerUtil.getHomeDirectory(), updateFilePath, CertificateUtil.KEYSTORE);
         if (Files.exists(keystorePath)) {
            try {
               CertificateUtil.isCertificateExists(
                  (X509Certificate)null, Paths.get(UpdateManagerUtil.getHomeDirectory(), updateFilePath).toString(), instanceConfig.getKeyStorePassword()
               );
            } catch (IOException | IllegalArgumentException var4) {
               return true;
            } catch (Exception var5) {
               out.log(Level.INFO, "Some exception occurred", (Throwable)var5);
            }
         }
      }

      return false;
   }

   static Path getReadMePropFile() {
      String patchVersion = "";
      if (isInvokedForAutoApplyOfPatches && !isInvokedFromAutoUpgrade) {
         patchVersion = UpdateManagerUtil.getXmlData(Paths.get(UpdateManagerUtil.getHomeDirectory(), "Patch", "inf.xml")).getPatchVersion();
      }

      if (patchPath != null && !patchPath.isEmpty() && patchVersion.isEmpty()) {
         patchVersion = UpdateManagerUtil.getInfXmlData(patchPath).getPatchVersion();
      }

      return Paths.get(UpdateManagerUtil.getHomeDirectory(), "Patch", patchVersion, "readMeVersion.props");
   }

   static void resetReadMe() {
      out.info("Resetting the readme version and edition");
      readmeVersion = null;
      readmeEdition = null;
   }

   static void reset(boolean isInstall) {
      XmlData xmlData = UpdateManagerUtil.getXmlData();
      if (isInstall && xmlData != null && confSubProductName != null) {
         UpdateData context = (UpdateData)xmlData.getContextTable().get(confSubProductName);
         if (context != null) {
            Object[] preClasses = context.getPreInstallArray();
            String[] folders = null;
            if (preClasses != null) {
               for (int i = 0; i < preClasses.length; i += 4) {
                  Properties props = (Properties)preClasses[i + 3];
                  if (props != null && props.containsKey("upgrade.jars.folders")) {
                     folders = props.getProperty("upgrade.jars.folders").split(",");
                     break;
                  }
               }
            }

            if (folders == null) {
               folders = new String[]{"lib/fips,lib/os-utils"};
            }

            for (String folder : folders) {
               out.log(
                  Level.INFO,
                  "Deleting folder_delete file if not deleted :: {0}",
                  Paths.get(UpdateManagerUtil.getHomeDirectory(), folder.concat("_delete")).toFile().delete()
               );
            }
         }
      }

      out.log(Level.INFO, "Going to reset the update_conf.xml configurations for installation :: {0}", isInstall);
      readConfFile(getUpdateConfPath());
      if (isInstall) {
         out.log(
            Level.INFO, "Deleting clean_new_jre file if not deleted ::{0}", Paths.get(UpdateManagerUtil.getHomeDirectory(), "clean_new_jre").toFile().delete()
         );
      } else if (xmlData != null) {
         Set<String> tempWritableFiles = xmlData.getTempFilesSet();
         String fileName = null;

         for (String tempWriteFiles : tempWritableFiles) {
            Path filePath = Paths.get(UpdateManagerUtil.getHomeDirectory(), tempWriteFiles);
            fileName = filePath.toString();
            if (!Files.isWritable(filePath)) {
               FileUtil.modifyFilePermission(fileName, true);
            }
         }
      }
   }

   public static String getRegion() {
      return "GLOBAL";
   }

   private static class DummyLogger extends PrintStream {
      Logger logger = null;

      public DummyLogger(boolean isSysOut) {
         super(System.err);
         if (isSysOut) {
            this.logger = Logger.getLogger("SYSOUT");
         } else {
            this.logger = Logger.getLogger("SYSERR");
         }
      }

      @Override
      public void println(String message) {
         this.log(message);
      }

      @Override
      public void println(Object message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(long message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(int message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(float message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(double message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(char[] message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(char message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(boolean message) {
         this.log(message ? "true" : "false");
      }

      @Override
      public void println() {
      }

      @Override
      public void print(String message) {
         this.log(message);
      }

      @Override
      public void print(Object message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(long message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(int message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(float message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(double message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(char[] message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(char message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(boolean message) {
         this.log(message ? "true" : "false");
      }

      @Override
      public void flush() {
      }

      @Override
      public void close() {
      }

      @Override
      public boolean checkError() {
         return false;
      }

      @Override
      protected void setError() {
      }

      @Override
      public void write(int b) {
         this.log(String.valueOf(b));
      }

      @Override
      public void write(byte[] buf, int off, int len) {
         this.log(new String(buf, off, len));
      }

      private void log(String logMessage) {
         this.logger.log(Level.INFO, logMessage);
      }
   }
}
