package com.adventnet.tools.update;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Map;
import java.util.Vector;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ClassLoaderUtil {
   private static final Logger LOGGER = Logger.getLogger(ClassLoader.class.getName());

   public static void unloadNativeLibraries() {
      try {
         int javaVersion = getJREVersion(System.getProperty("java.version"));
         ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
         Field field = ClassLoader.class.getDeclaredField("nativeLibraries");
         field.setAccessible(true);
         if (javaVersion <= 9) {
            for (Object o : (Vector)field.get(classLoader)) {
               String loadedLibName = (String)getField(o, "name").get(o);
               if (!restrictDLLUnload(loadedLibName)) {
                  invokeUnload(o);
               } else {
                  LOGGER.log(Level.INFO, "Finalize not called for :: {0}", loadedLibName);
               }
            }
         } else if (javaVersion > 9 && javaVersion < 15) {
            Map<String, Object> libraries = (ConcurrentHashMap)field.get(classLoader);
            if (libraries != null) {
               for (Object nativeLibrary : libraries.values()) {
                  Class<?> unloadingClass = Class.forName(nativeLibrary.getClass().getName() + "$Unloader");
                  Object unloadingInstance = null;
                  String loadedLibName = (String)getField(nativeLibrary, "name").get(nativeLibrary);
                  Constructor[] arr$ = unloadingClass.getDeclaredConstructors();
                  int len$ = arr$.length;
                  int i$ = 0;
                  if (i$ < len$) {
                     Constructor<?> unloadingConstructor = arr$[i$];
                     unloadingConstructor.setAccessible(true);
                     unloadingInstance = unloadingConstructor.newInstance(
                        loadedLibName, getField(nativeLibrary, "handle").getLong(nativeLibrary), getField(nativeLibrary, "isBuiltin").getBoolean(nativeLibrary)
                     );
                  }

                  if (!restrictDLLUnload(loadedLibName)) {
                     invokeUnload(unloadingInstance);
                  } else {
                     LOGGER.log(Level.INFO, "Finalize not called(jre 11 handling) for :: {0}", loadedLibName);
                  }
               }
            }
         }
      } catch (Throwable var13) {
         LOGGER.log(Level.SEVERE, "Error unloading native resources.", var13);
      }
   }

   private static boolean restrictDLLUnload(String loadedLibName) {
      if (loadedLibName != null && loadedLibName.endsWith(".dll")) {
         for (String dllName : Arrays.asList("jna")) {
            File loadedNativeLibrary = Paths.get(loadedLibName).toFile();
            if (loadedNativeLibrary.exists() && loadedNativeLibrary.getName().startsWith(dllName)) {
               return true;
            }
         }
      }

      return false;
   }

   private static void invokeUnload(Object unloadInstance) throws Exception {
      int javaVersion = getJREVersion(System.getProperty("java.version"));
      if (unloadInstance == null) {
         throw new NullPointerException("Unloading of dll's failed because the unloading method cannot be called as its instance is null");
      } else {
         if (javaVersion <= 9) {
            Method finalize = unloadInstance.getClass().getDeclaredMethod("finalize");
            finalize.setAccessible(true);
            finalize.invoke(unloadInstance);
         } else if (javaVersion > 9 && javaVersion < 15) {
            Class<?> threadClass = Class.forName("java.lang.Thread");
            Constructor<?> threadConstructor = threadClass.getConstructor(Runnable.class);
            threadConstructor.setAccessible(true);
            Object threadInstance = threadConstructor.newInstance(unloadInstance);
            Method unload = threadClass.getDeclaredMethod("start");
            unload.setAccessible(true);
            unload.invoke(threadInstance);
         }
      }
   }

   private static Field getField(Object nativeLibrary, String key) throws Exception {
      Field keyField = nativeLibrary.getClass().getDeclaredField(key);
      keyField.setAccessible(true);
      return keyField;
   }

   private static Integer getJREVersion(String version) {
      return version != null && !version.trim().isEmpty() ? Integer.parseInt(version.split("\\.")[0]) : 0;
   }
}
