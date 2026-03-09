package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.ClassLoaderUtil;
import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import java.io.File;
import java.io.FileFilter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLConnection;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.JOptionPane;

public class PreProcessor {
   private XmlData xmlData = null;
   private ZipFile zipFile = null;
   private String errorMsg = null;
   private FileFilter jarFileFilter = new FileFilter() {
      @Override
      public boolean accept(File f) {
         return f.isDirectory() || f.getName().endsWith(".jar") && !f.getName().equals("AdventNetUpdateManagerInstaller.jar") || f.getName().endsWith(".zip");
      }
   };

   public PreProcessor() {
   }

   public PreProcessor(XmlData xmlData, String ppmFile) throws Exception {
      this.cleanup();
      this.xmlData = xmlData;
      if (xmlData.getCustomPatchValidator() != null) {
         this.zipFile = new ZipFile(ppmFile);
         this.loadValidationClassFromPPM();
      }
   }

   public void cleanup() {
      if (new File(UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "tmp").exists()) {
         CommonUtil.deleteFiles(UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "tmp");
      }
   }

   private void loadValidationClassFromPPM() throws Exception {
      CustomPatchValidator cpv = this.xmlData.getCustomPatchValidator();
      if (cpv.getDependentClassesList() != null) {
         for (String dependentFile : cpv.getDependentClassesList()) {
            this.extract(
               dependentFile, UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "tmp" + File.separator + dependentFile
            );
         }
      }
   }

   private void extract(String fileToExtract, String pathToExtract) throws Exception {
      try {
         ZipEntry zEntry = this.zipFile.getEntry(fileToExtract);
         if (zEntry == null) {
            this.errorMsg = "File " + fileToExtract + " not found in ppm";
            throw new NullPointerException(this.errorMsg);
         } else {
            InputStream xmlUnzipper = this.zipFile.getInputStream(zEntry);
            this.extractFile(xmlUnzipper, pathToExtract);
         }
      } catch (Exception var5) {
         this.errorMsg = "Problem while extracting service pack validator";
         UpdateManagerUtil.setExitStatus(1);
         throw var5;
      }
   }

   private void extractFile(InputStream xmlUnzipper, String filePath) throws Exception {
      CommonUtil.createAllSubDirectories(filePath);
      FileOutputStream xmlFile = new FileOutputStream(filePath);
      int length = 0;
      byte[] dataRead = new byte[10240];

      while (length != -1) {
         length = xmlUnzipper.read(dataRead);
         if (length == -1) {
            break;
         }

         xmlFile.write(dataRead, 0, length);
      }

      xmlUnzipper.close();
      xmlFile.flush();
      xmlFile.close();
      InputStream var6 = null;
      FileOutputStream var7 = null;
   }

   public boolean invokeCustomSPValidation(String baseDir, String className, ArrayList<String> dependentList, XmlData xmlData) {
      URLClassLoader urlc = null;

      boolean bol;
      try {
         className = CommonUtil.convertfilenameToOsFilename(xmlData.getCustomPatchValidator().getValidatorClass());
         className = className.substring(0, className.lastIndexOf("."));
         if (File.separator.equals("/")) {
            className = className.replace('/', '.');
         } else {
            className = className.replace('\\', '.');
         }

         List<URL> classPathUrls = new ArrayList<>();

         for (String dependent : dependentList) {
            dependent = CommonUtil.convertfilenameToOsFilename(dependent);
            classPathUrls.add(new File(baseDir + File.separator + dependent).toURI().toURL());
         }

         Path classPathConf_Path = Paths.get(UpdateManagerUtil.getHomeDirectory(), "conf", "classpath.conf");
         if (classPathConf_Path.toFile().exists()) {
            Properties pathProperties = new Properties();

            try (InputStream is = new FileInputStream(classPathConf_Path.toFile())) {
               pathProperties.load(is);
            }

            for (Object key : pathProperties.keySet()) {
               String dirName = pathProperties.getProperty((String)key);
               Path folderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), dirName);
               this.addAllJarFilesOfFolderToList(folderPath.toFile(), classPathUrls);
            }
         } else {
            Path folderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "lib");
            this.addAllJarFilesOfFolderToList(folderPath.toFile(), classPathUrls);
            folderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "server", "default", "lib");
            this.addAllJarFilesOfFolderToList(folderPath.toFile(), classPathUrls);
         }

         Path binFolderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "bin");
         this.addAllJarFilesOfFolderToList(binFolderPath.toFile(), classPathUrls);
         URL[] urlarr = new URL[classPathUrls.size()];

         for (int i = 0; i < classPathUrls.size(); i++) {
            urlarr[i] = classPathUrls.get(i);
            URLConnection urlConn = urlarr[i].openConnection();
            urlConn.setDefaultUseCaches(false);
         }

         urlc = new URLClassLoader(urlarr);
         Thread.currentThread().setContextClassLoader(urlc);
         Class preClass = urlc.loadClass(className);
         Object preObj = preClass.newInstance();

         try {
            Method apu = preClass.getMethod("allowPatchUpgrade", xmlData.getClass());
            Boolean bolx = (Boolean)apu.invoke(preObj, xmlData);
            return bolx;
         } catch (Throwable var41) {
            if (UpdateManager.isGUI()) {
               JOptionPane.showMessageDialog(null, CommonUtil.getString(MessageConstants.PRE_VALIDATION_ERROR), "Problem in pre-validation.", 0);
            } else {
               ConsoleOut.print("\n" + CommonUtil.getString(MessageConstants.PRE_VALIDATION_ERROR) + "\n");
            }
         }

         bol = false;
      } catch (Exception var42) {
         var42.printStackTrace();
         return false;
      } finally {
         if (urlc != null) {
            try {
               urlc.close();
               ClassLoaderUtil.unloadNativeLibraries();
               URLClassLoader var47 = null;
            } catch (IOException var37) {
               Logger.getLogger(PreProcessor.class.getName()).log(Level.SEVERE, null, var37);
            }
         }
      }

      return bol;
   }

   private void addAllJarFilesOfFolderToList(File folder, List<URL> urls) throws MalformedURLException {
      if (folder.exists()) {
         for (File f : folder.listFiles(this.jarFileFilter)) {
            if (f.isDirectory()) {
               urls.add(new File(f.getPath() + '/').toURI().toURL());
            } else {
               urls.add(f.toURI().toURL());
            }
         }
      }
   }

   public String getErrorMessage() {
      return this.errorMsg;
   }

   public void closeZipFile() {
      try {
         this.zipFile.close();
      } catch (IOException var2) {
         Logger.getLogger(PreProcessor.class.getName()).log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }
   }
}
