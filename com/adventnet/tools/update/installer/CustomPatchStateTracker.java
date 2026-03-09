package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.ClassLoaderUtil;
import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import java.io.File;
import java.io.FileFilter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLConnection;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class CustomPatchStateTracker {
   private String patchInstallationStateTracker_implementationClassName;
   private List<String> dependentClassesList;
   private Properties props;
   private URLClassLoader urcl;
   private FileFilter jarFileFilter = new FileFilter() {
      @Override
      public boolean accept(File f) {
         return f.isDirectory() || f.getName().endsWith(".jar") && !f.getName().equals("AdventNetUpdateManagerInstaller.jar") || f.getName().endsWith(".zip");
      }
   };

   public CustomPatchStateTracker(Node trackerEntryNode) {
      this.process(trackerEntryNode);
   }

   private void process(Node trackerEntryNode) {
      this.patchInstallationStateTracker_implementationClassName = trackerEntryNode.getAttributes().getNamedItem("name").getNodeValue();
      NodeList dependentClassPathNodes = ((Element)trackerEntryNode).getElementsByTagName("dependentClassPath");
      if (dependentClassPathNodes != null) {
         this.dependentClassesList = new ArrayList<>();

         for (int i = 0; i < dependentClassPathNodes.getLength(); i++) {
            this.dependentClassesList.add(dependentClassPathNodes.item(i).getFirstChild().getNodeValue());
         }
      }

      NodeList propertyNodes = ((Element)trackerEntryNode).getElementsByTagName("property");
      if (propertyNodes != null) {
         this.props = new Properties();

         for (int j = 0; j < propertyNodes.getLength(); j++) {
            Element el = (Element)propertyNodes.item(j);
            this.props.setProperty(el.getAttribute("name"), el.getAttribute("value"));
         }
      }
   }

   public String getTrackerImplementationClassName() {
      return this.patchInstallationStateTracker_implementationClassName;
   }

   public List<String> getDependentClassesList() {
      return this.dependentClassesList;
   }

   public Properties getProperties() {
      return this.props;
   }

   public PatchInstallationStateTracker getTrackerInstance(Path patchFilePath) throws IOException, ClassNotFoundException, InstantiationException, IllegalAccessException {
      List<URL> classPathUrls = new ArrayList<>();
      if (this.dependentClassesList != null) {
         try (ZipFile patchZipFile = new ZipFile(patchFilePath.toFile())) {
            for (String dependentClass : this.dependentClassesList) {
               Path pathToExtract = Paths.get(UpdateManagerUtil.getHomeDirectory(), "Patch", "tmp", dependentClass);
               this.extract(patchZipFile, dependentClass, pathToExtract.toString());
               classPathUrls.add(pathToExtract.toUri().toURL());
            }
         }
      }

      Path classPathConf_Path = Paths.get(UpdateManagerUtil.getHomeDirectory(), "conf", "classpath.conf");
      if (classPathConf_Path.toFile().exists()) {
         Properties pathProperties = new Properties();
         InputStream is = null;

         try {
            is = new FileInputStream(classPathConf_Path.toFile());
            pathProperties.load(is);
         } finally {
            if (is != null) {
               is.close();
            }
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

      this.urcl = new URLClassLoader(urlarr);
      Thread.currentThread().setContextClassLoader(this.urcl);
      String className = this.patchInstallationStateTracker_implementationClassName;
      className = CommonUtil.convertfilenameToOsFilename(className);
      className = className.substring(0, className.lastIndexOf("."));
      if (File.separator.equals("/")) {
         className = className.replace('/', '.');
      } else {
         className = className.replace('\\', '.');
      }

      return (PatchInstallationStateTracker)this.urcl.loadClass(className).newInstance();
   }

   public void cleanup() throws IOException {
      if (this.urcl != null) {
         this.urcl.close();
         ClassLoaderUtil.unloadNativeLibraries();
      }

      if (new File(UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "tmp").exists()) {
         CommonUtil.deleteFiles(UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "tmp");
      }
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

   private void extract(ZipFile patchZipFile, String fileToExtract, String pathToExtract) throws IOException {
      ZipEntry zEntry = patchZipFile.getEntry(fileToExtract);
      if (zEntry == null) {
         throw new NullPointerException("File " + fileToExtract + " not found in ppm");
      } else {
         try (InputStream is = patchZipFile.getInputStream(zEntry)) {
            this.extractFile(is, pathToExtract);
         }
      }
   }

   private void extractFile(InputStream is, String filePath) throws IOException {
      CommonUtil.createAllSubDirectories(filePath);

      try (FileOutputStream fos = new FileOutputStream(filePath)) {
         int length = 0;
         byte[] dataRead = new byte[10240];

         while (length != -1) {
            length = is.read(dataRead);
            if (length == -1) {
               break;
            }

            fos.write(dataRead, 0, length);
         }
      }
   }
}
