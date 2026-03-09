package com.manageengine.ads.fw.common.util;

import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import javassist.CannotCompileException;
import javassist.ClassClassPath;
import javassist.ClassPool;
import javassist.CtClass;
import javassist.CtConstructor;
import javassist.CtField;
import javassist.CtNewConstructor;
import javassist.CtNewMethod;
import javassist.NotFoundException;
import org.apache.commons.lang3.StringUtils;

public class ClassGenerator {
   private static final Logger LOGGER = Logger.getLogger(ClassGenerator.class.getName());
   private static ClassGenerator instance;

   private ClassGenerator() {
   }

   public static synchronized ClassGenerator getInstance() {
      if (instance == null) {
         instance = new ClassGenerator();
      }

      return instance;
   }

   public Class generateClass(ClassTemplate classTemplate) {
      Class classObj = null;
      ClassPool classPool = ClassPool.getDefault();
      classPool.insertClassPath(new ClassClassPath(this.getClass()));
      this.setImportPackages(classPool, classTemplate);
      CtClass ctClass = classPool.makeClass(classTemplate.getClassName());

      try {
         this.setSuperClasses(classPool, ctClass, classTemplate);
         this.addClassFields(ctClass, classTemplate);
         this.addClassInitializer(ctClass, classTemplate);
         this.addConstructors(ctClass, classTemplate);
         this.addMethods(ctClass, classTemplate);
         this.writeToFile(ctClass, classTemplate);
         if (ctClass != null) {
            classObj = ctClass.toClass();
            ctClass.detach();
         }
      } catch (CannotCompileException var6) {
         LOGGER.log(Level.SEVERE, "Got Compile Exception while generating class", (Throwable)var6);
      } catch (NotFoundException var7) {
         LOGGER.log(Level.SEVERE, "Got NotFound Exception while generating class", (Throwable)var7);
      }

      return classObj;
   }

   private CtClass setSuperClasses(ClassPool classPool, CtClass ctClass, ClassTemplate classTemplate) throws NotFoundException, CannotCompileException {
      ArrayList<Class> superClasses = classTemplate.getSuperClasses();
      if (superClasses != null) {
         ArrayList<CtClass> interfaceClasses = null;

         for (Class superClass : superClasses) {
            if (superClass.isInterface()) {
               if (interfaceClasses == null) {
                  interfaceClasses = new ArrayList<>();
               }

               interfaceClasses.add(classPool.get(superClass.getName()));
            } else {
               ctClass.setSuperclass(classPool.get(superClass.getName()));
            }
         }

         if (interfaceClasses != null) {
            CtClass[] interfaceClassArray = new CtClass[interfaceClasses.size()];
            ctClass.setInterfaces(interfaceClasses.toArray(interfaceClassArray));
         }
      }

      return ctClass;
   }

   private ClassPool setImportPackages(ClassPool classPool, ClassTemplate classTemplate) {
      ArrayList<String> importPackages = classTemplate.getImportPackages();
      if (importPackages != null) {
         for (String imports : importPackages) {
            classPool.importPackage(imports);
         }
      }

      return classPool;
   }

   private CtClass addClassFields(CtClass ctClass, ClassTemplate classTemplate) {
      try {
         ArrayList<String> classFields = classTemplate.getFields();
         if (classFields != null) {
            for (String field : classFields) {
               CtField ctField = CtField.make(field, ctClass);
               ctClass.addField(ctField);
            }
         }
      } catch (CannotCompileException var7) {
         LOGGER.log(Level.SEVERE, "Got Compile Exception while adding class fields", (Throwable)var7);
      }

      return ctClass;
   }

   private CtClass addConstructors(CtClass ctClass, ClassTemplate classTemplate) {
      try {
         ArrayList<String> constructors = classTemplate.getConstructors();
         if (constructors != null) {
            for (String constructor : constructors) {
               ctClass.addConstructor(CtNewConstructor.make(constructor, ctClass));
            }
         }
      } catch (CannotCompileException var6) {
         LOGGER.log(Level.SEVERE, "Got Compile Exception while adding constructors", (Throwable)var6);
      }

      return ctClass;
   }

   private CtClass addClassInitializer(CtClass ctClass, ClassTemplate classTemplate) {
      try {
         String staticBlock = classTemplate.getStaticBlock();
         if (StringUtils.isNotEmpty(staticBlock)) {
            CtConstructor ctInitializer = ctClass.makeClassInitializer();
            ctInitializer.setBody(staticBlock);
         }
      } catch (CannotCompileException var5) {
         LOGGER.log(Level.SEVERE, "Got Compile Exception while adding initializer", (Throwable)var5);
      }

      return ctClass;
   }

   private CtClass addMethods(CtClass ctClass, ClassTemplate classTemplate) {
      ArrayList<String> methods = classTemplate.getMethods();

      try {
         for (String method : methods) {
            ctClass.addMethod(CtNewMethod.make(method, ctClass));
         }
      } catch (CannotCompileException var6) {
         LOGGER.log(Level.SEVERE, "Got Compile Exception while adding methods", (Throwable)var6);
      }

      return ctClass;
   }

   private CtClass writeToFile(CtClass ctClass, ClassTemplate classTemplate) {
      String classFileLocation = classTemplate.getClassFileLocation();
      if (classTemplate.isWriteToFile() && StringUtils.isNotEmpty(classFileLocation)) {
         try {
            ctClass.writeFile(classFileLocation);
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, "Got Exception while writing into file", (Throwable)var5);
         }
      }

      return ctClass;
   }
}
