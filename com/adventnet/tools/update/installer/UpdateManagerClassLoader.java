package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.ClassLoaderUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import java.io.File;
import java.io.FileFilter;
import java.io.FileInputStream;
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
import java.util.logging.Level;
import java.util.logging.Logger;

public class UpdateManagerClassLoader extends URLClassLoader {
   private static final Logger LOGGER = Logger.getLogger(UpdateManagerClassLoader.class.getName());
   private static URL[] urlArray;
   private static final FileFilter JAR_FILE_FILTER = new FileFilter() {
      @Override
      public boolean accept(File f) {
         return f.isDirectory() || f.getName().endsWith(".jar") && !f.getName().equals("AdventNetUpdateManagerInstaller.jar");
      }
   };

   public static void init() {
      try {
         List<URL> classPathUrls = new ArrayList<>();
         Path classPathConf_Path = Paths.get(UpdateManagerUtil.getHomeDirectory(), "conf", "classpath.conf");
         Properties pathProperties = new Properties();

         try (InputStream is = new FileInputStream(classPathConf_Path.toFile())) {
            pathProperties.load(is);
         }

         for (Object key : pathProperties.keySet()) {
            String dirName = pathProperties.getProperty((String)key);
            Path folderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), dirName);
            addAllJarFilesOfFolderToList(folderPath.toFile(), classPathUrls);
         }

         Path binFolderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "bin");
         addAllJarFilesOfFolderToList(binFolderPath.toFile(), classPathUrls);
         urlArray = new URL[classPathUrls.size()];

         for (int i = 0; i < classPathUrls.size(); i++) {
            urlArray[i] = classPathUrls.get(i);
            URLConnection urlConn = urlArray[i].openConnection();
            urlConn.setDefaultUseCaches(false);
         }
      } catch (IOException var16) {
         LOGGER.log(Level.SEVERE, var16.getMessage(), (Throwable)var16);
      }
   }

   UpdateManagerClassLoader() {
      super(urlArray);
   }

   public static UpdateManagerClassLoader getInstance() {
      init();
      return new UpdateManagerClassLoader();
   }

   @Override
   public void close() throws IOException {
      super.close();
      ClassLoaderUtil.unloadNativeLibraries();
   }

   static void addAllJarFilesOfFolderToList(File folder, List<URL> urls) throws MalformedURLException {
      if (folder.exists()) {
         File[] files = folder.listFiles(JAR_FILE_FILTER);
         if (files != null) {
            for (File f : files) {
               if (f.isDirectory()) {
                  urls.add(new File(f.getPath() + '/').toURI().toURL());
               } else {
                  urls.add(f.toURI().toURL());
               }
            }
         }
      }
   }

   static {
      init();
   }
}
