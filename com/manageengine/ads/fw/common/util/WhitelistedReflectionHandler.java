package com.manageengine.ads.fw.common.util;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashSet;

public class WhitelistedReflectionHandler {
   private Class<?> classobj = null;
   private HashSet<String> allowedMethods = null;

   public Class<?> forName(String className, String superClass) throws ClassNotFoundException, IllegalAccessException {
      Class<?> cla = Class.forName(className, false, this.getClass().getClassLoader());
      if (cla.getSuperclass().getName().equals(superClass)) {
         this.classobj = cla;
         return this.classobj;
      } else {
         throw new IllegalAccessException();
      }
   }

   public Class<?> forName(String className, HashSet<String> safeList) throws ClassNotFoundException, IllegalAccessException {
      if (safeList.contains(className)) {
         this.classobj = Class.forName(className);
         return this.classobj;
      } else {
         throw new IllegalAccessException();
      }
   }

   public Class<?> forName(String className, String allowedClass, HashSet<String> allowedMethods) throws ClassNotFoundException, IllegalAccessException {
      if (allowedClass.equals(className)) {
         this.classobj = Class.forName(className);
         this.allowedMethods = allowedMethods;
         return this.classobj;
      } else {
         throw new IllegalAccessException();
      }
   }

   public Class<?> forName(String className, String superClass, String interfaceClass) throws ClassNotFoundException, IllegalAccessException {
      Class<?> cla = Class.forName(className, false, this.getClass().getClassLoader());
      if (!this.findSuperClass(cla, superClass) && !isSuperInterface(cla, interfaceClass)) {
         throw new IllegalAccessException();
      } else {
         this.classobj = cla;
         return this.classobj;
      }
   }

   public Class<?> forName(String allowedSuperClass, HashSet<String> allowedInterfaces, String className) throws ClassNotFoundException, IllegalAccessException {
      Class<?> cla = Class.forName(className, false, this.getClass().getClassLoader());
      if (this.safeClassCheck(cla, allowedSuperClass, allowedInterfaces)) {
         this.classobj = cla;
         return this.classobj;
      } else {
         throw new IllegalAccessException();
      }
   }

   public Boolean safeClassCheck(Class<?> classObject, String allowedSuperClass, HashSet<String> allowedInterfaces) {
      Boolean isSecureClass = true;
      if (allowedSuperClass != null) {
         isSecureClass = this.findSuperClass(classObject, allowedSuperClass);
      }

      if (allowedInterfaces != null && isSecureClass) {
         isSecureClass = this.findInterfaces(classObject, allowedInterfaces);
      }

      return isSecureClass;
   }

   public boolean findSuperClass(Class<?> classObject, String superClass) {
      while (classObject != null && !classObject.getName().equals("java.lang.Object")) {
         if (classObject.getName().equals(superClass)) {
            return true;
         }

         classObject = classObject.getSuperclass();
      }

      return false;
   }

   public boolean findInterfaces(Class<?> classobj, HashSet<String> allowedInterfaces) {
      Class<?>[] interfaces = classobj.getInterfaces();

      for (Class<?> anInterface : interfaces) {
         if (!allowedInterfaces.contains(anInterface.getName())) {
            return false;
         }
      }

      return true;
   }

   public static boolean isSuperInterface(Class<?> classobj, String allowedInterface) {
      while (classobj != null && !classobj.getName().equals("java.lang.Object")) {
         Class<?>[] interfaces = classobj.getInterfaces();
         if (interfaces.length > 0) {
            for (Class<?> anInterface : interfaces) {
               if (allowedInterface.equals(anInterface.getName())) {
                  return true;
               }
            }
         }

         classobj = classobj.getSuperclass();
      }

      return false;
   }

   public Object newInstance() throws IllegalAccessException, InstantiationException, NoSuchMethodException, InvocationTargetException {
      if (this.classobj != null) {
         return this.classobj.getDeclaredConstructor().newInstance();
      } else {
         throw new InstantiationException();
      }
   }

   public Constructor getConstructor(Class<?>[] intArgsClass) throws NoSuchMethodException, InstantiationException {
      if (this.classobj != null) {
         return this.classobj.getConstructor(intArgsClass);
      } else {
         throw new InstantiationException();
      }
   }

   public Method getDeclaredMethod(String methodName, String allowedMethod) throws NoSuchMethodException, InstantiationException {
      if (this.classobj != null && methodName.equals(allowedMethod)) {
         return this.classobj.getDeclaredMethod(methodName);
      } else {
         throw new InstantiationException();
      }
   }

   public Method getDeclaredMethod(String methodName, Class[] parameters) throws NoSuchMethodException, IllegalAccessException {
      if (this.classobj != null && this.allowedMethods != null && this.allowedMethods.contains(methodName)) {
         return this.classobj.getDeclaredMethod(methodName, parameters);
      } else {
         throw new IllegalAccessException();
      }
   }
}
