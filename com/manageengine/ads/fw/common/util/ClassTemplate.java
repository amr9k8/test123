package com.manageengine.ads.fw.common.util;

import java.util.ArrayList;

public class ClassTemplate {
   private ArrayList<String> methods;
   private ArrayList<String> fields;
   private ArrayList<String> constructors;
   private ArrayList<String> importPackages;
   private ArrayList<Class> superClasses;
   private boolean writeToFile;
   private String className;
   private String classFileLocation;
   private String staticBlock;
   private String writeToFileLocation;

   public boolean isWriteToFile() {
      return this.writeToFile;
   }

   public void setWriteToFile(boolean writeToFile) {
      this.writeToFile = writeToFile;
   }

   @Deprecated
   public ArrayList<String> getImportPackages() {
      return this.importPackages;
   }

   @Deprecated
   public void setImportPackages(ArrayList<String> importPackages) {
      this.importPackages = importPackages;
   }

   public String getWriteToFileLocation() {
      return this.writeToFileLocation;
   }

   public void setWriteToFileLocation(String writeToFileLocation) {
      this.writeToFileLocation = writeToFileLocation;
   }

   public String getStaticBlock() {
      return this.staticBlock;
   }

   public void setStaticBlock(String staticBlock) {
      this.staticBlock = staticBlock;
   }

   public ArrayList getMethods() {
      return this.methods;
   }

   public void setMethods(ArrayList methods) {
      this.methods = methods;
   }

   public void setMethod(String method) {
      if (this.methods == null) {
         this.methods = new ArrayList<>();
      }

      this.methods.add(method);
   }

   public ArrayList getFields() {
      return this.fields;
   }

   public void setFields(ArrayList<String> fields) {
      this.fields = fields;
   }

   public ArrayList getConstructors() {
      return this.constructors;
   }

   public void setConstructors(ArrayList constructors) {
      this.constructors = constructors;
   }

   public String getClassName() {
      return this.className;
   }

   public void setClassName(String className) {
      this.className = className;
   }

   public String getClassFileLocation() {
      return this.classFileLocation;
   }

   public void setClassFileLocation(String classFileLocation) {
      this.classFileLocation = classFileLocation;
   }

   public ArrayList<Class> getSuperClasses() {
      return this.superClasses;
   }

   public void setSuperClasses(ArrayList<Class> superClasses) {
      this.superClasses = superClasses;
   }

   public void setSuperClass(Class superClass) {
      if (this.superClasses == null) {
         this.superClasses = new ArrayList<>();
      }

      this.superClasses.add(superClass);
   }
}
