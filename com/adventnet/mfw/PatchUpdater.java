package com.adventnet.mfw;

import com.adventnet.persistence.internal.AppResources;
import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.archive.ZipUtils;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.zip.ZipException;

class PatchUpdater {
   private static List<File> jarList = new ArrayList<>();
   private static final Logger OUT = Logger.getLogger(PatchUpdater.class.getName());
   private static String server_home = AppResources.SERVER_HOME;

   private static void getJars(File src, String extension, String contextName, boolean areLogsPrinted) {
      if (!areLogsPrinted) {
         for (File file : src.listFiles()) {
            String fileName = file.getName();
            if (file.isDirectory()) {
               OUT.log(Level.SEVERE, "The sub-folders of fixes cannot be parsed by PatchUpdater. Hence the directory \"" + fileName + "\" is SKIPPED");
            } else if (!fileName.endsWith(".jar") && !fileName.endsWith(".fjar") && !fileName.endsWith(".wjar")) {
               OUT.log(
                  Level.SEVERE,
                  "Except *.fjar, *.wjar, *.jar(classpath jars) should not be present inside fixes folder. Hence the file \"" + fileName + "\" is SKIPPED"
               );
            } else if (fileName.endsWith(".jar")) {
               if (!System.getProperty("java.class.path").contains("fixes" + File.separator + fileName)) {
                  OUT.log(Level.SEVERE, "The jar file \"" + fileName + "\" is not present in the classpath. Hence it is skipped");
               } else {
                  OUT.log(Level.SEVERE, "The file \"" + fileName + "\" is loaded in classpath");
               }
            }
         }
      }

      File[] fileList = FileUtils.listFiles(src, contextName, extension);
      String fileName = "";
      boolean isAdded = false;

      for (File filex : fileList) {
         fileName = filex.getName();
         isAdded = false;
         if (contextName != null) {
            if (fileName.startsWith(contextName + "_")) {
               isAdded = true;
            } else {
               OUT.log(Level.WARNING, "The filename \"" + fileName + "\" is invalid. Hence It is SKIPPED");
            }
         } else {
            isAdded = true;
         }

         if (isAdded) {
            jarList.add(filex);
            OUT.log(Level.INFO, filex.getName() + " is SELECTED.");
         }
      }
   }

   public static void createPatchToLoad(File src, File patch, List<String> contextList) throws Exception {
      for (String cntxt : contextList) {
         if (cntxt.equals("lib_fix")) {
            getJars(src, ".fjar", null, false);
            OUT.log(Level.INFO, "Number of .fjar(s) received from " + src.getPath() + " : " + jarList.size());
         } else {
            File patchDir = new File(server_home + File.separator + "webapps" + File.separator + cntxt + File.separator + "WEB-INF" + File.separator + "lib");
            if (patchDir.exists()) {
               getJars(src, ".wjar", cntxt, true);
               OUT.log(Level.INFO, "Number of .wjar(s) received from " + src.getPath() + " : " + jarList.size());
               patch = new File(patchDir.getPath() + File.separator + "tempPatch.jar");
               if (patch.exists()) {
                  patch.delete();
               }
            } else {
               OUT.log(
                  Level.SEVERE,
                  "The Given Context " + cntxt + "/WEB-INF/lib is not available. Hence PatchUpdater skipped those archives which are starts with " + cntxt
               );
            }
         }

         if (jarList.size() > 0) {
            selectJarEntriesToCreatePatch(patch);
            if (patch.getName().equals("tempPatch.jar") && patch.exists()) {
               File destPath = new File(
                  server_home + File.separator + "webapps" + File.separator + cntxt + File.separator + "WEB-INF" + File.separator + "classes"
               );
               if (!destPath.exists()) {
                  OUT.log(Level.INFO, "is classes directory created in " + cntxt + " :: " + destPath.mkdir());
               }

               List<Pattern> excludePattern = new ArrayList<>();
               excludePattern.add(Pattern.compile("META-INF/MANIFEST.MF"));
               ZipUtils.unZip(patch.getAbsolutePath(), destPath.getAbsolutePath(), null, excludePattern);
               if (patch.exists()) {
                  patch.delete();
               }
            }

            jarList.clear();
         }
      }
   }

   public static void deleteAllClassFiles(File fileToDelete) {
      File[] files = fileToDelete.listFiles();

      for (File file : files) {
         if (file.isDirectory()) {
            deleteAllClassFiles(file);
         }

         if (file.getName().endsWith(".class")) {
            file.delete();
         }
      }

      if (fileToDelete.listFiles().length == 0 && !fileToDelete.getName().equals("classes")) {
         fileToDelete.delete();
      }
   }

   private static void selectJarEntriesToCreatePatch(File patch) throws Exception {
      List<String> selectedJarEntries = new ArrayList<>();
      JarOutputStream target = null;
      JarFile primaryJar = null;
      File checkFileCorrupted = null;

      try {
         target = new JarOutputStream(new FileOutputStream(patch, true), new Manifest());

         for (int i = 0; i < jarList.size(); i++) {
            checkFileCorrupted = jarList.get(i);
            primaryJar = new JarFile(checkFileCorrupted);
            JarEntry selectedEntry = null;
            Enumeration<JarEntry> jarEntryList = primaryJar.entries();

            while (jarEntryList.hasMoreElements()) {
               JarEntry entryOfPrimaryJar = jarEntryList.nextElement();
               long lastCompiledTimeForJar1 = entryOfPrimaryJar.getTime();
               entryOfPrimaryJar = new JarEntry(entryOfPrimaryJar.getName());
               primaryJar = new JarFile(jarList.get(i));
               selectedEntry = entryOfPrimaryJar;
               if (!entryOfPrimaryJar.toString().contains("META-INF") && !selectedJarEntries.contains(entryOfPrimaryJar.toString())) {
                  for (int j = i; j < jarList.size(); j++) {
                     JarFile secondaryJar = new JarFile(jarList.get(j));
                     JarEntry entryOfSecondaryJar;
                     if (!entryOfPrimaryJar.isDirectory()
                        && !secondaryJar.getName().equals(primaryJar.getName())
                        && (entryOfSecondaryJar = (JarEntry)secondaryJar.getEntry(entryOfPrimaryJar.toString())) != null
                        && !entryOfSecondaryJar.toString().contains("META-INF")) {
                        long lastCompiledTimeForJar2 = entryOfSecondaryJar.getTime();
                        if (lastCompiledTimeForJar1 < lastCompiledTimeForJar2) {
                           selectedEntry = new JarEntry(entryOfSecondaryJar.getName());
                           primaryJar = secondaryJar;
                           lastCompiledTimeForJar1 = lastCompiledTimeForJar2;
                        }
                     }
                  }

                  selectedJarEntries.add(selectedEntry.toString());
                  if (!selectedEntry.isDirectory()) {
                     OUT.log(Level.SEVERE, selectedEntry.getName() + " is selected from " + primaryJar.getName());
                  }

                  try {
                     putJarEntriesIntoNewJar(selectedEntry, primaryJar, target);
                  } catch (Exception var26) {
                     patch.delete();
                  }
               }
            }
         }
      } catch (ZipException var27) {
         if (checkFileCorrupted != null) {
            OUT.log(Level.SEVERE, "" + var27);
            OUT.log(Level.SEVERE, "REMOVE " + checkFileCorrupted.getName() + " from fixes folder");
         }
      } catch (Exception var28) {
         OUT.log(Level.SEVERE, "" + var28);
         OUT.log(Level.SEVERE, "Exception Occurred. Is created patch deleted : " + patch.delete());
         throw var28;
      } finally {
         if (target != null) {
            try {
               target.close();
            } catch (IOException var25) {
               OUT.log(Level.SEVERE, "Exception Occurred while closing OUTPUTSTREAM. Is created patch deleted : " + patch.delete());
               var25.printStackTrace();
               throw var25;
            }
         }
      }
   }

   private static void putJarEntriesIntoNewJar(JarEntry jarEntry, JarFile selectedJar, JarOutputStream target) throws Exception {
      target.putNextEntry(jarEntry);
      InputStream is = null;

      try {
         is = selectedJar.getInputStream(jarEntry);
         byte[] buffer = new byte[1024];
         int len = 0;

         while ((len = is.read(buffer)) != -1) {
            target.write(buffer, 0, len);
         }

         target.flush();
      } catch (IOException var16) {
         OUT.log(Level.SEVERE, "" + var16);
         throw var16;
      } finally {
         try {
            target.closeEntry();
         } catch (Exception var15) {
            var15.printStackTrace();
            throw var15;
         }

         if (is != null) {
            try {
               is.close();
            } catch (Exception var14) {
               var14.printStackTrace();
               throw var14;
            }
         }
      }
   }
}
