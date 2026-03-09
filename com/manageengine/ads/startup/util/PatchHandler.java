package com.manageengine.ads.startup.util;

import java.io.File;
import java.io.FileWriter;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.commons.io.FileUtils;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class PatchHandler {
   private static final String PATCH_VERSIONS = "PatchVersions.json";
   private static JSONObject configProperties = new JSONObject();
   private static final String WRAPPER_PATH = "WRAPPER_PATH";
   private static final String WRAPPER_EXE = "WRAPPER_EXE";
   private static final String LIB_PATH = "LIB_PATH";
   private static boolean isConfigured = false;
   private static boolean isWrapperConfigEnabled = false;
   private static boolean isWrapperExeEnabled = false;
   private static String fixesFolderName = "meonefix";

   public static void initProperties() {
      try {
         File config = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "PatchUpdateInfo.xml");
         if (config.exists()) {
            DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
            DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
            Document doc = dBuilder.parse(config);
            doc.getDocumentElement().normalize();
            NodeList propertyNodes = doc.getElementsByTagName("Property");

            for (int i = 0; i < propertyNodes.getLength(); i++) {
               Node baseNode = propertyNodes.item(i);
               String propertyName = baseNode.getAttributes().getNamedItem("name").getNodeValue();
               String propertyValue = baseNode.getAttributes().getNamedItem("value").getNodeValue();
               propertyValue = propertyValue.replaceAll("(?<!^)([\\\\/])", Matcher.quoteReplacement(File.separator));
               configProperties.put(propertyName, propertyValue);
            }

            if (configProperties.has("WRAPPER_PATH")) {
               isWrapperConfigEnabled = true;
            }

            if (configProperties.has("WRAPPER_EXE")) {
               isWrapperExeEnabled = true;
            }

            if (configProperties.has("FIXES_FOLDER_NAME")) {
               fixesFolderName = configProperties.optString("FIXES_FOLDER_NAME", "meonefix");
            }

            isConfigured = true;
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void loadStartupPatch() {
      try {
         if (!isConfigured || !isWrapperConfigEnabled) {
            return;
         }

         File source = new File(System.getProperty("server.home") + File.separator + "fixes");
         File mdestn = new File(System.getProperty("server.home") + File.separator + configProperties.optString("LIB_PATH", null) + File.separator + "fix");
         File adsdestn = new File(System.getProperty("server.home") + File.separator + fixesFolderName);
         File versions = new File(System.getProperty("server.home") + File.separator + fixesFolderName + File.separator + "PatchVersions.json");
         File patch = new File(mdestn.getPath() + File.separator + "patch.jar");
         if (!mdestn.exists()) {
            mdestn.mkdir();
         }

         if (!adsdestn.exists()) {
            adsdestn.mkdir();
         }

         if (patch.exists()) {
            patch.delete();
         }

         if (source.exists()) {
            File[] srcFiles = source.listFiles();
            if (srcFiles != null && srcFiles.length > 0) {
               cleanPatch();
               JSONObject currentVersion = new JSONObject();

               for (File currentFile : srcFiles) {
                  if (currentFile.getName().endsWith("fjar")) {
                     currentVersion.put(currentFile.getName(), FileUtil.determineCRC(currentFile));
                  }
               }

               if (versions.exists() && !checkForDiff(source, versions)) {
                  return;
               }

               if (!versions.exists()) {
                  versions.createNewFile();
               }

               FileWriter fileWriter = new FileWriter(versions);
               fileWriter.write(currentVersion.toString());
               fileWriter.flush();
               fileWriter.close();
               List<String> contextList = new ArrayList<>();
               contextList.add("lib_fix");
               Class patchUpdater = Class.forName("com.adventnet.mfw.PatchUpdater");
               Class[] cArg = new Class[]{File.class, File.class, List.class};
               Method createPatch = patchUpdater.getDeclaredMethod("createPatchToLoad", cArg);
               createPatch.setAccessible(true);
               createPatch.invoke(null, source, patch, contextList);
               if (patch.exists()) {
                  File newPatch = new File(adsdestn.getPath() + File.separator + "patch_" + System.currentTimeMillis() + ".jar");
                  FileUtils.copyFile(patch, newPatch);
                  if (modifyWrapperClasspath(newPatch)) {
                     WrapperManager.restart();
                  }
               } else if (revertOriginalWrapper()) {
                  WrapperManager.restart();
               }
            } else if (revertOriginalWrapper()) {
               WrapperManager.restart();
            } else {
               File[] adsFiles = adsdestn.listFiles();

               for (File currentFilex : adsFiles) {
                  currentFilex.delete();
               }

               adsdestn.delete();
            }
         } else if (revertOriginalWrapper()) {
            WrapperManager.restart();
         } else {
            File[] adsFiles = adsdestn.listFiles();

            for (File currentFilex : adsFiles) {
               currentFilex.delete();
            }

            adsdestn.delete();
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   private static void cleanPatch() {
      try {
         String fileName = System.getProperty("server.home") + File.separator + configProperties.optString("WRAPPER_PATH", null);
         File file = new File(fileName);
         List<String> lines = FileUtils.readLines(file);

         for (int i = 0; i <= lines.size() - 1; i++) {
            String line = lines.get(i).trim();
            if (line.startsWith("wrapper.java.classpath.1")) {
               if (!line.contains("/" + fixesFolderName + "/")) {
                  return;
               }

               String[] props = line.split("=");
               String patch = props[1].substring(props[1].lastIndexOf("/") + 1, props[1].length());
               File adsdestn = new File(System.getProperty("server.home") + File.separator + fixesFolderName);
               File[] fileList = adsdestn.listFiles();
               if (fileList != null) {
                  for (File currentFile : fileList) {
                     if (!patch.equals(currentFile.getName()) && !currentFile.getName().equals("PatchVersions.json")) {
                        currentFile.delete();
                     }
                  }
               }

               return;
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   private static boolean modifyWrapperClasspath(File patch) {
      boolean isModified = false;

      try {
         String wrapperPath = configProperties.optString("WRAPPER_PATH", null);
         String fileName = System.getProperty("server.home") + File.separator + wrapperPath;
         File file = new File(fileName);
         List<String> lines = FileUtils.readLines(file);
         String previousLine = null;
         String patchPath = "";
         if (isWrapperExeEnabled) {
            String wrapperExePath = configProperties.optString("WRAPPER_EXE", null);
            int count = 0;

            for (int i = 1; i < wrapperExePath.length(); i++) {
               if (wrapperExePath.charAt(i) == File.separatorChar) {
                  patchPath = patchPath + "../";
               }
            }
         } else {
            patchPath = "../";
         }

         patchPath = patchPath + fixesFolderName + "/" + patch.getName();
         int classPathNum = 2;

         for (int ix = 0; ix <= lines.size() - 1; ix++) {
            String line = lines.get(ix).trim();
            if (line.startsWith("wrapper.java.classpath") && !isModified) {
               if (line.endsWith(patchPath)) {
                  return false;
               }

               if (line.contains("/" + fixesFolderName + "/")) {
                  lines.set(ix, "wrapper.java.classpath.1=" + patchPath);
                  isModified = true;
                  break;
               }

               previousLine = line;
               lines.set(ix, "wrapper.java.classpath.1=" + patchPath);
               isModified = true;
            } else if (previousLine != null && previousLine.startsWith("wrapper.java.classpath")) {
               String[] props = previousLine.split("=");
               if (props.length == 2) {
                  String finalPath = "wrapper.java.classpath." + classPathNum++ + "=" + props[1];
                  lines.set(ix, finalPath);
               }

               previousLine = line;
            } else if (isModified) {
               lines.set(ix, previousLine);
               previousLine = line;
            }
         }

         if (previousLine != null) {
            if (previousLine.startsWith("wrapper.java.classpath")) {
               String[] props = previousLine.split("=");
               if (props.length == 2) {
                  previousLine = "wrapper.java.classpath." + classPathNum + "=" + props[1];
               }
            }

            lines.add(previousLine);
         }

         if (isModified) {
            String backupFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "wrapper_original.conf";
            File backup = new File(backupFileName);
            if (!backup.exists()) {
               FileUtils.copyFile(file, backup);
            }

            FileUtils.writeLines(file, lines);
         }
      } catch (Exception var13) {
         isModified = false;
         var13.printStackTrace();
      }

      return isModified;
   }

   private static boolean revertOriginalWrapper() {
      boolean isModified = false;

      try {
         String fileName = System.getProperty("server.home") + File.separator + configProperties.optString("WRAPPER_PATH", null);
         File file = new File(fileName);
         List<String> lines = FileUtils.readLines(file);
         boolean doUpdate = false;

         for (int i = 0; i <= lines.size() - 1; i++) {
            String line = lines.get(i).trim();
            if (line.startsWith("wrapper.java.classpath")) {
               if (line.contains("/" + fixesFolderName + "/")) {
                  lines.remove(i);
                  line = lines.get(i).trim();
                  isModified = true;
                  doUpdate = true;
               }

               if (doUpdate && line.startsWith("wrapper.java.classpath")) {
                  String[] props = line.split("=");
                  props[0] = props[0].substring(0, props[0].lastIndexOf(".") + 1) + (Integer.parseInt(props[0].replaceAll("[^0-9]", "")) - 1);
                  String finalPath = props[0] + "=" + props[1];
                  lines.set(i, finalPath);
               }
            }
         }

         if (isModified) {
            FileUtils.writeLines(file, lines);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return isModified;
   }

   private static boolean checkForDiff(File fixesDir, File versionJSON) {
      try {
         File[] patchList = fixesDir.listFiles();
         if (patchList != null && patchList.length > 0) {
            int fileCount = 0;
            JSONObject existingVersion = new JSONObject(FileUtil.getFileContent(versionJSON.getPath(), null));

            for (File currentFile : patchList) {
               long checkSum = FileUtil.determineCRC(currentFile);
               if (currentFile.getName().endsWith("fjar")) {
                  fileCount++;
                  if (existingVersion.optLong(currentFile.getName()) != checkSum) {
                     return true;
                  }
               }
            }

            if (existingVersion.length() != fileCount) {
               return true;
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return false;
   }

   static {
      initProperties();
   }
}
