package com.manageengine.ads.startup.actions;

import com.adventnet.tools.update.util.JarFileUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.roboupdate.RoboUpdateFileUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdateUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdater;
import com.manageengine.ads.fw.roboupdate.process.RoboUpdateInfoParser;
import com.manageengine.ads.fw.roboupdate.process.RoboUpdateProcessUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.startup.process.InvokeClass;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipException;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;

public class RoboUpdateManager implements InvokeClass {
   public static String homeDir = "";
   public static List<String> classpathList = null;
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String jreFolder = "jre";
   private static Boolean isJREUpdated = false;
   private static String message = "";

   @Override
   public void executeProgram(Properties addionalParams, String[] args) {
      String ppmLib = "ppmLib";
      String buildNo = null;
      RoboUpdateInfoParser parser = null;
      JSONObject patchDetails = null;
      Boolean isJREUpdaterEnabled = false;

      try {
         logger.log(Level.INFO, "RoboUpdateManager.executeProgram : " + System.getProperty("java.version"));
         RoboUpdateManager.homeDir = RoboUpdateUtil.getHomeDir();
         String classPath = null;
         String nativePath = null;
         String roboupdate = System.getProperty("roboupdate");
         String patchLocation = RoboUpdateManager.homeDir + "/Patch/Roboupdate";
         String productBuildNo = CommonUtil.getBuildNumber();
         RoboUpdateFileUtil.removePreviousPatchFromFile(Long.parseLong(productBuildNo));
         patchDetails = RoboUpdateFileUtil.getPatchForUpdateFromFile();
         logger.log(Level.INFO, "Patch details from file : " + patchDetails);
         String tempPPMDir = patchLocation + File.separator + "temp";
         String ppmFileName = null;
         String fileName = RoboUpdateUtil.getParserFilePath(patchDetails, tempPPMDir);
         logger.log(Level.INFO, "RoboUpdateInfo file : " + fileName);
         Boolean skipRoboUpdate = fileName == null || patchDetails != null && patchDetails.optString("status").equals(String.valueOf(131056L));
         boolean isNewStartupEnabled = false;
         if (!skipRoboUpdate && patchDetails != null) {
            parser = new RoboUpdateInfoParser(fileName);
            buildNo = patchDetails.optString("buildNo", null);
            String ppmPatch = patchDetails.optString("patchFile", null);
            ppmFileName = ppmPatch.substring(ppmPatch.lastIndexOf("/") + 1);
            String ppmFilePath = patchLocation + File.separator + ppmFileName;
            File ppmFile = new File(ppmFilePath);
            if (!ppmFile.exists()) {
               logger.log(Level.WARNING, "PPM File " + ppmFilePath + " is absent");
               skipRoboUpdate = true;
            } else {
               patchDetails.put("startTime", new Date().getTime());
               RoboUpdateFileUtil.updateAuditToFile(patchDetails);
               isNewStartupEnabled = System.getProperty("useNewStartup") != null && System.getProperty("useNewStartup").equalsIgnoreCase("true");
               boolean useNewStartup = parser.getProperty("useNewStartup") != null && parser.getProperty("useNewStartup").equalsIgnoreCase("true");
               boolean isRoboUpdaterStarted = roboupdate != null && roboupdate.equalsIgnoreCase("true");
               if (isNewStartupEnabled) {
                  replaceWrapper(RoboUpdateManager.homeDir);
                  useNewStartup = false;
               }

               if (useNewStartup && !isRoboUpdaterStarted) {
                  try {
                     if (updateWrapper(RoboUpdateManager.homeDir, ppmLib, "false", "true")) {
                        classpathList = parser.getClasspathForProcess("Roboupdater");
                        copyFilesToPPMLib(classpathList, RoboUpdateManager.homeDir, ppmLib);
                        copyStartupJar(RoboUpdateManager.homeDir, ppmLib, ppmFilePath);
                        RoboUpdateProcessUtil.setRUTempProp("isNewStartupJarReplaced", "true");
                        WrapperManager.restart();
                     }
                  } catch (Exception var28) {
                     replaceWrapper(RoboUpdateManager.homeDir);
                     logger.log(Level.INFO, "Unable to Update Wrapper File : ", (Throwable)var28);
                  }
               }

               logger.log(Level.INFO, "Gonna update jre : " + (roboupdate != null && roboupdate.equalsIgnoreCase("true")));
               String jreProcessorClassName = parser.getProcessInfo("JREUpdater", "className");
               isJREUpdaterEnabled = jreProcessorClassName != null;
               executeJREProcess(isJREUpdaterEnabled, patchDetails, parser);
            }
         }

         logger.log(Level.INFO, "jre update status : " + isJREUpdated);
         if (!skipRoboUpdate && (!isJREUpdaterEnabled || isJREUpdaterEnabled && isJREUpdated)) {
            classpathList = parser.getClasspathForProcess("Roboupdater");
            ArrayList dependentClassList = parser.getDependentJarForProcess("Roboupdater");
            List dependentClassPathList = parser.getDependentClassPathForProcess("Roboupdater");
            logger.log(Level.INFO, "roboupdate status : " + roboupdate);
            if (roboupdate != null && roboupdate.equalsIgnoreCase("true")) {
               classPath = RoboUpdateUtil.constructClassPath(classpathList, dependentClassPathList, RoboUpdateManager.homeDir, ppmLib, tempPPMDir);
               nativePath = RoboUpdateManager.homeDir + File.separator + ppmLib + File.separator + "native";
               replaceWrapper(RoboUpdateManager.homeDir);
            } else {
               tempPPMDir = patchDetails != null ? tempPPMDir : null;
               classPath = RoboUpdateUtil.constructClassPath(classpathList, dependentClassPathList, RoboUpdateManager.homeDir, null, tempPPMDir);
               nativePath = RoboUpdateManager.homeDir + File.separator + "lib" + File.separator + "native";
               roboupdate = "false";
               checkUpdateManager(RoboUpdateManager.homeDir + File.separator + "lib");
               if (!isNewStartupEnabled) {
                  deletePPMLib(RoboUpdateManager.homeDir, ppmLib);
               }
            }

            if (patchDetails != null) {
               JarFileUtil.extractJarFile(patchLocation + File.separator + ppmFileName, dependentClassList, new File(tempPPMDir));
            }

            String backUpDir = parser.getProperty("backUpLocation") == null ? "/patch/roboupdate/Backup" : parser.getProperty("backUpLocation");
            String command = "\""
               + RoboUpdateManager.homeDir
               + "\\"
               + jreFolder
               + "\\bin\\java.exe\"  -Djava.library.path=\""
               + nativePath
               + "\" -Dserver.home=\""
               + RoboUpdateManager.homeDir
               + "\" -Ddb.home=\""
               + System.getProperty("db.home")
               + "\" -DbackUpDir=\""
               + backUpDir
               + "\" -Droboupdate="
               + roboupdate
               + " -DisNewStartupEnabled="
               + isNewStartupEnabled
               + " -DppmLib="
               + ppmLib
               + " -DjreFolder="
               + jreFolder
               + " -Dconf.dir=\""
               + RoboUpdateManager.homeDir
               + "\\conf\" -Djava.util.logging.manager=org.apache.juli.ClassLoaderLogManager -Djava.util.logging.config.file=\""
               + RoboUpdateManager.homeDir
               + "/conf/logging.properties\"  -Dlog.dir=\""
               + RoboUpdateManager.homeDir
               + "\\ppmLog\" -cp \""
               + classPath
               + "\" com.manageengine.ads.fw.roboupdate.RoboUpdater";
            logger.log(Level.INFO, "Command to call RoboUpdater : " + command);
            message = process(command);
            logger.log(Level.INFO, "Response from RoboUpdater : " + message);
            logger.log(Level.INFO, "RoboUpdateManager.executeProgram after processed : " + System.getProperty("java.version"));
         } else {
            logger.log(
               Level.INFO,
               "Skipping RoboUpdate as status are isJREUpdated: "
                  + isJREUpdated
                  + " isJREUpdaterEnabled : "
                  + isJREUpdaterEnabled
                  + " skipRoboUpdate: "
                  + skipRoboUpdate
            );
            if (!isNewStartupEnabled) {
               deletePPMLib(RoboUpdateManager.homeDir, ppmLib);
            }
         }

         File tempDir = new File(patchLocation + File.separator + "temp");
         FileUtils.deleteDirectory(tempDir);
      } catch (ZipException var29) {
         logger.log(Level.INFO, "PPM File corrupted");
         RoboUpdateFileUtil.resetUpdateProcess();
      } catch (IOException var30) {
         logger.log(Level.WARNING, "Error(Find Stack Trace Below) : " + var30.getMessage());
         var30.printStackTrace();
      } catch (Exception var31) {
         logger.log(Level.INFO, "Exception while executing RoboUpdateManager : " + var31.getMessage());
         var31.printStackTrace();
      }

      if (message.equalsIgnoreCase("error")
         || message.equalsIgnoreCase("RESTORE FAILED")
         || message.equalsIgnoreCase("SERVICE PACK INSTALLATION FAILED")
         || message.equalsIgnoreCase("REVERT PRE PROCESSOR FAILED")) {
         WrapperManager.stop(1);
      } else if (message.equalsIgnoreCase("RESTART SERVER")) {
         if (jreFolder.equals("jre_new")
            || new File(RoboUpdateManager.homeDir + File.separator + "lib" + File.separator + "AdventNetUpdateManagerInstaller.jar_new").exists()) {
            addPreLaunchEntriesToWrapper(buildNo);
         }

         String homeDir = System.getProperty("product.home");
         if (new File(homeDir + File.separator + "bin", "wrapper_old.exe").exists()) {
            logger.log(Level.INFO, "Wrapper exe change exists, adding wrapper exe upgrade to wrapper ");
            if (WrapperManager.isLaunchedAsService()) {
               File serviceFile = new File(homeDir + File.separator + "bin" + File.separator + "wrapper.service");
               if (!serviceFile.exists()) {
                  try {
                     logger.log(Level.INFO, "wrapper.service file creation status : {0}", serviceFile.createNewFile());
                  } catch (IOException var27) {
                     logger.log(Level.SEVERE, "Error occurred when creating a wrapper.service file", (Throwable)var27);
                  }
               }
            }

            try {
               File pidFile = new File(homeDir + File.separator + "bin" + File.separator + "wrapper.pid");
               if (pidFile.exists()) {
                  pidFile.delete();
               }

               pidFile.createNewFile();
               FileUtils.writeStringToFile(pidFile, String.valueOf(WrapperManager.getWrapperPID()));
            } catch (IOException var26) {
               logger.log(Level.SEVERE, "Error occurred when creating a wrapper.pid file", (Throwable)var26);
            }

            addWrapperUpgradeToWrapper();
         }

         WrapperManager.restart();
      } else if (message.equalsIgnoreCase("RESTART FOR NEW INSTALLER")) {
         try {
            checkUpdateManager(RoboUpdateManager.homeDir + File.separator + "lib");
            copyFilesToPPMLib(classpathList, RoboUpdateManager.homeDir, ppmLib);
            WrapperManager.restart();
         } catch (Exception var25) {
            var25.printStackTrace();
         }
      } else if (message.equalsIgnoreCase("RESTART FOR UPDATE")) {
         try {
            if (updateWrapper(RoboUpdateManager.homeDir, ppmLib, String.valueOf(jreFolder.equals("jre_new")), "false")) {
               copyFilesToPPMLib(classpathList, RoboUpdateManager.homeDir, ppmLib);
               WrapperManager.restart();
            }
         } catch (Exception var24) {
            replaceWrapper(RoboUpdateManager.homeDir);
            WrapperManager.restart();
            var24.printStackTrace();
         }
      }

      logger.log(Level.INFO, "jre revert : " + isJREUpdaterEnabled + " : " + patchDetails + " : " + parser);
      if (isJREUpdaterEnabled && jreFolder.equals("jre_new") && patchDetails != null && parser != null) {
         String command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "JREUpdater", "REVERT");
         command = command + " 64";
         logger.log(Level.INFO, "jre updater revert command : " + command);
         message = process(command);
      }

      if (parser != null) {
         checkClassPathAndRestart();
      }
   }

   public static String process(String command) {
      String message = "";

      try {
         ArrayList commandList = new ArrayList();
         commandList.add("cmd.exe");
         commandList.add("/c");
         commandList.add(command);
         ProcessBuilder probuilder = new ProcessBuilder(commandList);
         Process p1 = probuilder.start();
         ProcessStreamReader inputReader = new ProcessStreamReader(p1.getInputStream(), System.out);
         ProcessStreamReader outputReader = new ProcessStreamReader(p1.getErrorStream(), System.err);
         inputReader.start();
         outputReader.start();
         p1.waitFor();
         inputReader.join();
         outputReader.join();
         message = inputReader.getExitMessage();
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while executing command : " + command + "\nError : " + var7);
         var7.printStackTrace();
      }

      return message;
   }

   private static void checkClassPathAndRestart() {
      try {
         ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
         String ruClassFileString = classLoader.getResource("com/manageengine/ads/fw/roboupdate/RoboUpdater.class").toURI().getRawSchemeSpecificPart();
         URI ruClassFileURI = URI.create(ruClassFileString);
         String classPath = ruClassFileURI.getRawPath();
         if (classPath.contains("ppmLib")) {
            replaceWrapper(homeDir);
            JSONObject patchDetails = RoboUpdateFileUtil.getPatchForUpdateFromFile();
            Long status = patchDetails.getLong("status");
            if (!status.equals(512L) && !status.equals(131056L)) {
               RoboUpdateFileUtil.removePatchDetailsFromFile(patchDetails.getLong("productId"), patchDetails.getLong("buildNo"));
            }

            WrapperManager.restart();
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in checkClassPathAndRestart: " + var6);
      }
   }

   public static void replaceWrapper(String homeDir) {
      try {
         File previousWrapper = new File(homeDir, "/conf/wrapper_old.conf");
         if (previousWrapper.exists()) {
            FileUtils.copyFile(previousWrapper, new File(homeDir, "/conf/wrapper.conf"));
         }
      } catch (Exception var2) {
         var2.printStackTrace();
         logger.log(Level.INFO, "Unable to replce Wrapper File : " + var2);
      }
   }

   public static boolean updateWrapper(String homeDir, String ppmLib, String isJREUpdated, String useNewStartup) throws Exception {
      String wrapperLocation = homeDir + "/conf/wrapper.conf";
      int classpathIndex = 1;
      int additionalPathIndex = 1;
      int libraryPathIndex = 1;
      File oldWrapper = new File(homeDir + "/conf/wrapper_old.conf");
      FileUtils.copyFile(new File(wrapperLocation), oldWrapper);
      if (oldWrapper.exists()) {
         List<String> wrapperData = FileUtils.readLines(new File(wrapperLocation), (String)null);
         String binLocation = homeDir + File.separator + "bin";
         String newLibLocation = homeDir + File.separator + ppmLib;
         if (System.getProperty("isNewStartupEnabled") == null && new File(newLibLocation).exists()) {
            try {
               logger.log(Level.INFO, "Going to clear ppmLib");
               FileUtils.cleanDirectory(new File(newLibLocation));
            } catch (Exception var24) {
               logger.log(Level.INFO, "Exception while deleting files in PPMLib : " + var24);
            }
         }

         String[] wildCardPaths = new String[]{"/*", "/*.jar", "/"};
         String currentWildCardPath = null;
         boolean isNewStartupEnabled = System.getProperty("isNewStartupEnabled") != null && System.getProperty("isNewStartupEnabled").equalsIgnoreCase("true");

         for (int i = 0; i < wrapperData.size(); i++) {
            String line = wrapperData.get(i);
            if (!line.startsWith("#")) {
               if (line.contains("wrapper.java.classpath") || line.contains("wrapper.java.library.path")) {
                  String[] data = line.split("=");
                  if (data.length > 1) {
                     String filePath = data[1].trim();
                     boolean isWildCard = false;

                     for (String wildCardPath : wildCardPaths) {
                        if (filePath.endsWith(wildCardPath)) {
                           isWildCard = true;
                           currentWildCardPath = wildCardPath;
                           filePath = filePath.substring(0, filePath.lastIndexOf(wildCardPath));
                           break;
                        }
                     }

                     File file = new File(binLocation, filePath);
                     if (file.exists()) {
                        if (!file.isDirectory()) {
                           if (!isNewStartupEnabled) {
                              FileUtils.copyFile(file, new File(newLibLocation, file.getName()));
                           }

                           if (data[0].contains("wrapper.java.classpath")) {
                              line = "wrapper.java.classpath." + classpathIndex + "=.." + File.separator + ppmLib + File.separator + file.getName();
                              classpathIndex++;
                           } else {
                              line = "wrapper.java.library.path." + libraryPathIndex + "=.." + File.separator + ppmLib + File.separator + file.getName();
                              libraryPathIndex++;
                           }

                           wrapperData.set(i, line);
                        } else if (isWildCard) {
                           if (!isNewStartupEnabled) {
                              FileUtils.copyDirectory(file, new File(newLibLocation, file.getName()));
                           }

                           if (data[0].contains("wrapper.java.classpath")) {
                              line = "wrapper.java.classpath."
                                 + classpathIndex
                                 + "=.."
                                 + File.separator
                                 + ppmLib
                                 + File.separator
                                 + file.getName()
                                 + currentWildCardPath;
                              classpathIndex++;
                           } else {
                              line = "wrapper.java.library.path."
                                 + libraryPathIndex
                                 + "=.."
                                 + File.separator
                                 + ppmLib
                                 + File.separator
                                 + file.getName()
                                 + currentWildCardPath;
                              libraryPathIndex++;
                           }

                           wrapperData.set(i, line);
                        } else if (!file.getName().equals("lib")) {
                           if (!isNewStartupEnabled) {
                              FileUtils.copyDirectory(file, new File(newLibLocation, file.getName()));
                           }

                           if (data[0].contains("wrapper.java.classpath")) {
                              line = "wrapper.java.classpath." + classpathIndex + "=.." + File.separator + ppmLib + File.separator + file.getName();
                              classpathIndex++;
                           } else {
                              line = "wrapper.java.library.path." + libraryPathIndex + "=.." + File.separator + ppmLib + File.separator + file.getName();
                              libraryPathIndex++;
                           }

                           wrapperData.set(i, line);
                        } else {
                           wrapperData.set(i, null);
                        }
                     } else {
                        wrapperData.set(i, null);
                     }
                  }
               } else if (line.contains("wrapper.java.additional")) {
                  String additionalPath = line.split("=")[0];
                  int currentIndex = Integer.parseInt(additionalPath.split("\\.")[3]);
                  if (currentIndex > additionalPathIndex) {
                     additionalPathIndex = currentIndex;
                  }
               }
            }
         }

         String roboupdate = String.valueOf(useNewStartup.equalsIgnoreCase("false"));
         wrapperData.add("wrapper.java.additional." + ++additionalPathIndex + "=-Droboupdate=" + roboupdate);
         wrapperData.add("wrapper.java.additional." + ++additionalPathIndex + "=-DuseJRENew=" + isJREUpdated);
         wrapperData.add("wrapper.java.additional." + ++additionalPathIndex + "=-DuseNewStartup=" + useNewStartup);
         wrapperData.add("wrapper.successful_invocation_time=15");
         wrapperData.add(
            "wrapper.java.classpath."
               + classpathIndex
               + "=.."
               + File.separator
               + ppmLib
               + File.separator
               + "RoboUpdate"
               + File.separator
               + "lib"
               + File.separator
               + "ManageEngineADSFStartup.jar"
         );
         logger.log(Level.INFO, "Wrapper Data in RoboUpdateManager : " + wrapperData);
         FileUtils.writeLines(new File(wrapperLocation), null, wrapperData);
         return true;
      } else {
         return false;
      }
   }

   public static void copyFilesToPPMLib(List<String> filestoCopy, String homeDir, String ppmLibName) {
      try {
         String[] wildCardPaths = new String[]{"\\*", "\\*.jar"};

         for (String fileName : filestoCopy) {
            for (String wildCardPath : wildCardPaths) {
               if (fileName.endsWith(wildCardPath)) {
                  fileName = fileName.substring(0, fileName.lastIndexOf(wildCardPath));
               }
            }

            File file = new File(homeDir, fileName);
            logger.log(Level.INFO, "fileName1 : " + fileName + " : " + file.exists() + " : " + file.isDirectory() + " : " + file.getName());
            if (file.exists() && !file.isDirectory()) {
               FileUtils.copyFile(file, new File(homeDir + File.separator + ppmLibName, file.getName()));
            } else if (file.exists()) {
               String dirName = !"lib".equals(file.getName()) ? file.getName() : "";
               FileUtils.copyDirectory(file, new File(homeDir + File.separator + ppmLibName, dirName));
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception while trying to copy files to PPMLib : " + var10);
         var10.printStackTrace();
      }
   }

   public static void copyStartupJar(String homeDir, String ppmLibName, String ppmFile) {
      try {
         File delFile = new File(homeDir + File.separator + ppmLibName + File.separator + "lib" + File.separator + "ManageEngineADSFStartup.jar");
         ArrayList<String> filestoCopy = new ArrayList<>();
         filestoCopy.add("lib/ManageEngineADSFStartup.jar");
         File file = new File(ppmFile);
         if (file.exists()) {
            String tempDir = homeDir + File.separator + ppmLibName + File.separator + "RoboUpdate";
            JarFileUtil.extractJarFile(ppmFile, filestoCopy, new File(tempDir));
            String extractedFile = tempDir + File.separator + "lib" + File.separator + "ManageEngineADSFStartup.jar";
            File newFile = new File(extractedFile);
            if (newFile.exists()) {
               delFile.delete();
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception while trying to cpoy startupJars : " + var9);
         var9.printStackTrace();
      }
   }

   private static String constructClassPath(List<String> referencedFiles, List<String> dependentClassFiles, String homeDir, String ppmLib, String tempPPMDir) {
      StringBuilder result = new StringBuilder();

      for (String file : referencedFiles) {
         if (!dependentClassFiles.contains(file)) {
            result.append(homeDir);
            if (ppmLib != null) {
               String[] fileName = file.split("\\\\");
               result.append(File.separator + ppmLib + File.separator + fileName[fileName.length - 1]);
            } else {
               result.append(file);
            }

            result.append(";");
         }
      }

      for (String filex : dependentClassFiles) {
         String tempFile = tempPPMDir != null ? tempPPMDir : homeDir;
         result.append(tempFile + filex + ";");
      }

      return result.toString();
   }

   private static void checkUpdateManager(String libDirectory) {
      try {
         String updateManagerNewFileName = "AdventNetUpdateManagerInstaller.jar_new";
         String updateManagerExistingFileName = "AdventNetUpdateManagerInstaller.jar";
         File file = new File(libDirectory, updateManagerNewFileName);
         if (file.exists()) {
            FileUtils.copyFile(file, new File(libDirectory, updateManagerExistingFileName));
            file.delete();
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while trying to cpoy UpdateManager jar : " + var4);
         var4.printStackTrace();
      }
   }

   private static void checkPersistenceConfiguration(String homeDir) {
      try {
         File databaseParamsNewFile = new File(homeDir + File.separator + "conf", "database_params.conf_new");
         File persistenceConfigNewFile = new File(homeDir + File.separator + "conf", "Persistence/persistence-configurations.xml_new");
         if (databaseParamsNewFile.exists()) {
            FileUtils.copyFile(databaseParamsNewFile, new File(homeDir + File.separator + "conf", "database_params.conf"));
            databaseParamsNewFile.delete();
         }

         if (persistenceConfigNewFile.exists()) {
            FileUtils.copyFile(persistenceConfigNewFile, new File(homeDir + File.separator + "conf", "Persistence/persistence-configurations.xml"));
            persistenceConfigNewFile.delete();
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception while trying to copy database config files : " + var3);
         var3.printStackTrace();
      }
   }

   private static void deletePPMLib(String homeDir, String ppmLibName) {
      try {
         File file = new File(homeDir, ppmLibName);
         if (file.exists()) {
            FileUtils.deleteDirectory(new File(homeDir, ppmLibName));
         }
      } catch (IOException var3) {
         var3.printStackTrace();
      }
   }

   public static void backupConfiguration(String homeDir) {
      try {
         FileUtils.copyFile(
            new File(homeDir + File.separator + "conf", "database_params.conf"), new File(homeDir + File.separator + "conf", "database_params.conf_old")
         );
         FileUtils.copyFile(
            new File(homeDir + File.separator + "conf", "/Persistence/persistence-configurations.xml"),
            new File(homeDir + File.separator + "conf", "/Persistence/persistence-configurations.xml_old")
         );
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception while trying to copy database config files : " + var2);
         var2.printStackTrace();
      }
   }

   private static void addWrapperUpgradeToWrapper() {
      try {
         String wrapperLocation = homeDir + File.separator + "conf" + File.separator + "wrapper.conf";
         List<String> wrapperData = FileUtils.readLines(new File(wrapperLocation), (String)null);
         wrapperData.add(
            "wrapper.event.jvm_prelaunch.command.argv.1=\".." + File.separator + "bin" + File.separator + "adsf" + File.separator + "ADSWrapperUpgrade.bat\""
         );
         wrapperData.add("wrapper.event.jvm_prelaunch.command.block=TRUE");
         wrapperData.add("wrapper.event.jvm_prelaunch.command.block.timeout=20");
         wrapperData.add("wrapper.event.jvm_prelaunch.command.on_exit.0=CONTINUE");
         wrapperData.add("wrapper.event.jvm_prelaunch.command.on_exit.default=CONTINUE");
         String backupFileName = homeDir + File.separator + "conf" + File.separator + "wrapper_wrapperexe_upgrade.conf";
         File backup = new File(backupFileName);
         FileUtils.copyFile(new File(wrapperLocation), backup);
         FileUtils.writeLines(new File(wrapperLocation), null, wrapperData);
         logger.log(Level.INFO, "Successfully added wrapper exe upgrade to wrapper file");
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while trying to add wrapper exe upgrade to wrapper file : " + var4);
         var4.printStackTrace();
      }
   }

   private static void addPreLaunchEntriesToWrapper(String buildNo) {
      try {
         JSONArray arr = RoboUpdateFileUtil.getAuditFromFile();
         Boolean writeToFile = false;
         String wrapperLocation = homeDir + "/conf/wrapper.conf";
         List<String> wrapperData = FileUtils.readLines(new File(wrapperLocation), (String)null);
         logger.log(Level.INFO, "Audit Data : " + buildNo + " : " + arr);

         for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject json = arr.getJSONObject(i);
            String tempBuildNo = json.optString("buildNo");
            String updateStatus = json.optString("updateStatus");
            if (buildNo.equals(tempBuildNo)) {
               if ("true".equals(updateStatus)) {
                  if (!wrapperData.contains(
                     "wrapper.event.jvm_prelaunch.command.argv.1=\".."
                        + File.separator
                        + "bin"
                        + File.separator
                        + "adsf"
                        + File.separator
                        + "ADSChangeJRE.bat\""
                  )) {
                     wrapperData.add(
                        "wrapper.event.jvm_prelaunch.command.argv.1=\".."
                           + File.separator
                           + "bin"
                           + File.separator
                           + "adsf"
                           + File.separator
                           + "ADSChangeJRE.bat\""
                     );
                     wrapperData.add("wrapper.event.jvm_prelaunch.command.block=TRUE");
                     wrapperData.add("wrapper.event.jvm_prelaunch.command.block.timeout=20");
                     wrapperData.add("wrapper.event.jvm_prelaunch.command.on_exit.0=CONTINUE");
                     wrapperData.add("wrapper.event.jvm_prelaunch.command.on_exit.default=CONTINUE");
                     writeToFile = true;
                  }
               } else if ("false".equals(updateStatus)) {
                  File tempDir = new File(homeDir + File.separator + "jre_new");
                  FileUtils.deleteDirectory(tempDir);
                  logger.log(Level.INFO, "Jre_new folder is deleted sucessfully");
               }
            }
         }

         if (writeToFile) {
            FileUtils.writeLines(new File(wrapperLocation), null, wrapperData);
            logger.log(Level.INFO, "Sucessfully added jre corrector to wrapper file");
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception while trying to add jre connector to wrapper file : " + var10);
         var10.printStackTrace();
      }
   }

   private static String executeJREProcess(boolean isJREUpdaterEnabled, JSONObject patchDetails, RoboUpdateInfoParser parser) throws Exception {
      String buildNo = patchDetails.optString("buildNo", null);
      String useJRENew = System.getProperty("useJRENew");
      if (useJRENew != null && useJRENew.equalsIgnoreCase("true")) {
         isJREUpdated = true;
         jreFolder = "jre_new";
      } else if (isJREUpdaterEnabled) {
         String version = patchDetails.optString("version", null);
         String ppmPatch = patchDetails.optString("patchFile", null);
         String command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "JREUpdater", "PREINSTALL");
         message = process(command + " " + version + " " + buildNo + " " + ppmPatch);
         command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "JREUpdater", "INSTALL");
         logger.log(Level.INFO, "jre updater command : " + command);
         message = process(command);
         Properties prop = RoboUpdateProcessUtil.convertStringToProperties(URLDecoder.decode(message, "UTF-8"));
         logger.log(Level.INFO, "Jre Updater status : " + prop);
         String status = prop.get("STATUS_MESSAGE") != null ? (String)prop.get("STATUS_MESSAGE") : "FAILED";
         if (status.equals("SUCCESS")) {
            isJREUpdated = true;
            jreFolder = "jre_new";
            command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "JREUpdater", "POSTINSTALL");
            process(command + " " + version + " " + buildNo + " " + ppmPatch + " true");
         } else if (status.equals("ALREADY UPDATED")) {
            isJREUpdated = true;
            jreFolder = "jre";
            command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "JREUpdater", "POSTINSTALL");
            process(command + " " + version + " " + buildNo + " " + ppmPatch + " true");
         } else {
            jreFolder = "jre";
            command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "JREUpdater", "POSTINSTALL");
            process(command + " " + version + " " + buildNo + " " + ppmPatch + " false");
            command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "JREUpdater", "REVERT");
            command = command + " 262144";
            process(command);
            ADSResourceBundle systemRb = RoboUpdater.getRUBundle(parser.getProperty("systemResourceBundleName"));
            String mailMessage = MessageFormat.format(systemRb.getString("ads.support.robo_update.jre_updatefailed.message"), CommonUtil.getBuildNumber());
            RoboUpdater.sendMail(systemRb.getString("ads.support.robo_update.jre_updatefailed.title"), mailMessage, systemRb);
         }
      }

      return message;
   }
}
