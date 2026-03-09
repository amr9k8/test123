package com.zoho.mickey.tools;

import com.adventnet.persistence.internal.AppResources;
import com.zoho.framework.utils.FileUtils;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javassist.ClassPath;
import javassist.ClassPool;
import javassist.LoaderClassPath;
import javassist.NotFoundException;
import javassist.util.HotSwapAgent;

public class RuntimePatchUpdaterImpl implements RuntimePatchUpdater {
   private static final Logger LOGGER = Logger.getLogger(RuntimePatchUpdaterImpl.class.getName());

   private static synchronized void loadPatches(boolean reload) throws Exception {
      Path fixesDirectory = Paths.get(AppResources.SERVER_HOME, "fixes");
      if (!Files.isDirectory(fixesDirectory)) {
         LOGGER.log(Level.SEVERE, "Directory {0} does not exists", fixesDirectory);
      } else {
         List<Path> fjars = null;

         try (Stream<Path> fileStream = Files.list(fixesDirectory)) {
            fjars = fileStream.filter(x$0 -> {
               return Files.isRegularFile(x$0);
            }).filter(path -> {
               return path.toString().endsWith(".fjar");
            }).collect(Collectors.toList());
         }

         if (fjars.isEmpty()) {
            LOGGER.log(Level.SEVERE, "No fjars to load");
         } else {
            LOGGER.log(Level.INFO, "Going to update jars {0}", fjars);
            Path originalClassesDir = fixesDirectory.resolve("original");
            if (!reload && Files.exists(originalClassesDir)) {
               FileUtils.deleteDir(originalClassesDir.toFile());
            }

            if (!Files.exists(originalClassesDir)) {
               Files.createDirectory(originalClassesDir);
            }

            String classCopyDir = originalClassesDir.toAbsolutePath().toString();
            ClassPool currentClassPool = new ClassPool(ClassPool.getDefault());
            currentClassPool.appendClassPath(new LoaderClassPath(Thread.currentThread().getContextClassLoader()));
            ClassPool classPool = new ClassPool();
            Map<String, JarEntry> classMap = new HashMap<>();

            for (Path fjar : fjars) {
               File fjarFile = fjar.toFile();
               classPool.appendClassPath(new RuntimePatchUpdaterImpl.JarClassPath(fjarFile));

               try (JarFile jarfile = new JarFile(fjarFile)) {
                  Enumeration<JarEntry> iterator = jarfile.entries();

                  while (iterator.hasMoreElements()) {
                     JarEntry entry = iterator.nextElement();
                     String className = entry.getName();
                     if (isClass(className)) {
                        className = mapToClassName(className);
                        if (!classMap.containsKey(className)) {
                           classMap.put(className, entry);
                        } else if (entry.getLastModifiedTime().compareTo(classMap.get(className).getLastModifiedTime()) > 0) {
                           classMap.replace(className, entry);
                        }
                     }
                  }
               }
            }

            for (String className : classMap.keySet()) {
               LOGGER.log(Level.WARNING, "Going to load {0}", className);
               Class<?> currentClass = Thread.currentThread().getContextClassLoader().loadClass(className);
               if (currentClass == null) {
                  throw new RuntimeException("Unable to fetch class :: " + className + " from the JVM");
               }

               if (!reload) {
                  currentClassPool.get(className).writeFile(classCopyDir);
               }

               HotSwapAgent.redefine(currentClass, classPool.get(className));
               LOGGER.log(Level.INFO, "Loaded all jars");
            }
         }
      }
   }

   private static String mapToClassName(String className) {
      className = isClass(className) ? className.substring(0, className.length() - ".class".length()) : className;
      className = className.replace('/', '.');
      return className.replace('\\', '.');
   }

   private static boolean isClass(String className) {
      return className.endsWith(".class");
   }

   public synchronized void loadOriginalClasses(String... classesToLoad) throws Exception {
      Path originalClassesDir = Paths.get(AppResources.SERVER_HOME, "fixes", "original");
      if (!Files.isDirectory(originalClassesDir)) {
         LOGGER.log(Level.SEVERE, "Directory {0} does not exists", originalClassesDir);
      } else {
         String originalDir = originalClassesDir.toAbsolutePath().toString();
         ClassPool classPool = new ClassPool(ClassPool.getDefault());
         classPool.appendClassPath(originalDir);
         List<Path> classes = new ArrayList<>();
         boolean revertAll = false;
         if (classesToLoad.length > 0) {
            List<String> classesInDir = Files.walk(originalClassesDir).filter(path -> {
               return isClass(path.toString().trim());
            }).map(Path::toString).collect(Collectors.toList());

            for (String thisClass : classesToLoad) {
               if (classesInDir.contains(thisClass.trim())) {
                  classes.add(Paths.get(thisClass.trim()));
               }
            }
         } else {
            classes.addAll(Files.walk(originalClassesDir).filter(path -> {
               return isClass(path.toString().trim());
            }).collect(Collectors.toList()));
            revertAll = true;
         }

         LOGGER.log(Level.INFO, "Classes to be reverted :{0}", classes.size());

         for (Path classFile : classes) {
            String className = classFile.toAbsolutePath().toString().substring(originalDir.length() + 1);
            className = mapToClassName(className);
            LOGGER.log(Level.INFO, "Reverting the class : {0}", className);
            Class<?> currentClass = Thread.currentThread().getContextClassLoader().loadClass(className);
            HotSwapAgent.redefine(currentClass, classPool.get(className));
            if (!revertAll) {
               FileUtils.deleteFile(classFile.toFile());
            }
         }

         if (revertAll || Files.walk(originalClassesDir).noneMatch(path -> {
            return isClass(path.toString().trim());
         })) {
            FileUtils.deleteDir(originalDir);
         }
      }
   }

   public void reloadPatches() throws Exception {
      loadPatches(true);
   }

   public void loadPatches() throws Exception {
      loadPatches(false);
   }

   static class JarClassPath implements ClassPath {
      List<String> jarfileEntries;
      String jarfileURL;

      JarClassPath(File fjarFile) throws IOException {
         this.jarfileURL = URLDecoder.decode(fjarFile.getCanonicalFile().toURI().toURL().toExternalForm(), "UTF-8");

         try (JarFile jarfile = new JarFile(fjarFile)) {
            this.jarfileEntries = new ArrayList<>();

            for (JarEntry je : Collections.list(jarfile.entries())) {
               String entryName = je.getName();
               if (RuntimePatchUpdaterImpl.isClass(entryName)) {
                  this.jarfileEntries.add(entryName);
               }
            }
         }
      }

      public InputStream openClassfile(String classname) throws NotFoundException {
         URL jarURL = this.find(classname);
         if (null != jarURL) {
            try {
               URLConnection con = jarURL.openConnection();
               con.setUseCaches(false);
               return con.getInputStream();
            } catch (IOException var4) {
               throw new NotFoundException("broken jar file?: " + classname);
            }
         } else {
            return null;
         }
      }

      public URL find(String classname) {
         String jarname = classname.replace('.', '/') + ".class";
         if (this.jarfileEntries.contains(jarname)) {
            try {
               return new URL(String.format("jar:%s!/%s", this.jarfileURL, jarname));
            } catch (MalformedURLException var4) {
               RuntimePatchUpdaterImpl.LOGGER.log(Level.SEVERE, var4.toString(), (Throwable)var4);
            }
         }

         return null;
      }

      @Override
      public String toString() {
         return this.jarfileURL == null ? "<null>" : this.jarfileURL;
      }
   }
}
