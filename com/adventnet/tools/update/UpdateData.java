package com.adventnet.tools.update;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.Vector;

public class UpdateData {
   private Vector contextVector = null;
   private Object[] preInstallArray = null;
   private Object[] postInstallArray = null;
   private String readme = null;
   private String contextType = null;
   private String description = null;
   private String contextPath = null;
   private String contextName = null;
   private Vector dependencyVector = null;
   private ArrayList newFilesList = null;
   private ArrayList zipFilesList = null;
   private Hashtable<String, Set<String>> jarEntriesToBeDeleted = null;
   private Set<String> filesToBeDeleted = null;
   private Map<String, String> eulaMap = null;

   public UpdateData() {
      this.contextVector = new Vector();
      this.preInstallArray = new Object[0];
      this.postInstallArray = new Object[0];
      this.dependencyVector = new Vector();
      this.newFilesList = new ArrayList();
      this.zipFilesList = new ArrayList();
      this.jarEntriesToBeDeleted = new Hashtable<>();
      this.filesToBeDeleted = new TreeSet<>();
      this.eulaMap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
   }

   public void setContextVector(Vector vec) {
      this.contextVector = vec;
   }

   public Vector getContextVector() {
      return this.contextVector;
   }

   public void setNewFileGroup(ArrayList list) {
      this.newFilesList = list;
   }

   public ArrayList getNewFileGroup() {
      return this.newFilesList;
   }

   public void setZipFileGroup(ArrayList list) {
      this.zipFilesList = list;
   }

   public ArrayList getZipFileGroup() {
      return this.zipFilesList;
   }

   public void setDependencyContext(Vector depVector) {
      this.dependencyVector = depVector;
   }

   public Vector getDependencyVector() {
      return this.dependencyVector;
   }

   public void setPreInstallArray(Object[] array) {
      this.preInstallArray = array;
   }

   public void setPostInstallArray(Object[] array) {
      this.postInstallArray = array;
   }

   public Object[] getPreInstallArray() {
      return this.preInstallArray;
   }

   public Object[] getPostInstallArray() {
      return this.postInstallArray;
   }

   public void setContextName(String name) {
      this.contextName = name;
   }

   public void setContextType(String type) {
      this.contextType = type;
   }

   public String getContextType() {
      return this.contextType;
   }

   public void setContextDescription(String desc) {
      this.description = desc;
   }

   public String getContextDescription() {
      return this.description;
   }

   public String getContextName() {
      return this.contextName;
   }

   public void setContextReadme(String read) {
      this.readme = read;
   }

   public String getContextReadme() {
      return this.readme;
   }

   public void setContextPath(String path) {
      this.contextPath = path;
   }

   public String getContextPath() {
      return this.contextPath;
   }

   public void markFileForDelete(String deletedFile) {
      this.filesToBeDeleted.add(deletedFile);
   }

   public Set<String> getFilesMarkedForDelete() {
      return this.filesToBeDeleted;
   }

   public void markJarEntriesForDelete(String jarName, Set<String> entriesToBeDeleted) {
      if (this.jarEntriesToBeDeleted.containsKey(jarName)) {
         for (String fileName : this.jarEntriesToBeDeleted.get(jarName)) {
            entriesToBeDeleted.add(fileName);
         }
      }

      this.jarEntriesToBeDeleted.put(jarName, entriesToBeDeleted);
   }

   public Hashtable<String, Set<String>> getAllJarEntriesMarkedForDelete() {
      return this.jarEntriesToBeDeleted;
   }

   public Set<String> getJarEntriesMarkedForDelete(String jarName) {
      return this.jarEntriesToBeDeleted.get(jarName);
   }

   public Set<String> getJarNamesContainingDeleteEntries() {
      return this.jarEntriesToBeDeleted.keySet();
   }

   public Map<String, String> getEula() {
      return this.eulaMap;
   }

   public void setEula(Map<String, String> eulaMap) {
      this.eulaMap.putAll(eulaMap);
   }
}
