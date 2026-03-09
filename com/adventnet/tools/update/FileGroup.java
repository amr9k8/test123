package com.adventnet.tools.update;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.Vector;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

public class FileGroup {
   private String relativeFilePath = "";
   private Vector jarNames = null;
   private Vector fileNames = null;
   private List<String> tempWritableFiles = null;
   private Set<String> deletedFileNames = null;
   private ConditionalFileGroup conditionalFileGroup;

   public FileGroup() {
      this.jarNames = new Vector();
      this.fileNames = new Vector();
      this.tempWritableFiles = new ArrayList<>();
      this.deletedFileNames = new TreeSet<>();
   }

   public Vector getFileNameVector() {
      return this.fileNames;
   }

   public Vector getJarNameVector() {
      return this.jarNames;
   }

   public void setRelativeFilePath(String st) {
      this.relativeFilePath = st;
   }

   public void addDeletedFileEntry(String fileName) {
      this.deletedFileNames.add(fileName);
   }

   public List<String> getTempWritableFiles() {
      return Collections.unmodifiableList(this.tempWritableFiles);
   }

   public void addTempWritableFiles(String tempWritableFile) {
      this.tempWritableFiles.add(tempWritableFile);
   }

   /** @deprecated */
   public List getDeletedFilesList() {
      return new ArrayList<>(this.deletedFileNames);
   }

   public Set<String> getDeletedFiles() {
      return this.deletedFileNames;
   }

   public void setCondition(NamedNodeMap attributes) {
      if (attributes != null) {
         this.validate(attributes);
         this.conditionalFileGroup = new ConditionalFileGroup();
         Node exists = attributes.getNamedItem("exists");
         Node notExists = attributes.getNamedItem("not-exists");
         Node condition = attributes.getNamedItem("condition");
         if (exists != null) {
            this.conditionalFileGroup.setCriteria(ConditionalFileGroup.FileUpgradeCriteria.EXISTS, exists.getNodeValue());
         }

         if (notExists != null) {
            this.conditionalFileGroup.setCriteria(ConditionalFileGroup.FileUpgradeCriteria.NOT_EXISTS, notExists.getNodeValue());
         }

         if (condition != null) {
            String value = condition.getNodeValue();
            if (value.equalsIgnoreCase("or")) {
               this.conditionalFileGroup.setCondition(ConditionalFileGroup.FileUpgradeCondition.OR);
            } else {
               this.conditionalFileGroup.setCondition(ConditionalFileGroup.FileUpgradeCondition.AND);
            }
         }
      }
   }

   public ConditionalFileGroup getCondition() {
      return this.conditionalFileGroup;
   }

   public void setCondition(ConditionalFileGroup fileGroup) {
      this.conditionalFileGroup = fileGroup;
   }

   public FileGroup filterBasedOnConditionAndGet() {
      ConditionalFileGroup fileGroup = this.conditionalFileGroup;
      return fileGroup != null && !fileGroup.isConditionSatisfied() ? new FileGroup() : this;
   }

   private void validate(NamedNodeMap attributes) {
      if (attributes != null) {
         Node exists = attributes.getNamedItem("exists");
         Node notExists = attributes.getNamedItem("not-exists");
         Node condition = attributes.getNamedItem("condition");
         if (exists != null && (exists.getNodeValue() == null || exists.getNodeValue().trim().isEmpty())) {
            throw new IllegalArgumentException("Exists criteria is specified for fileGroup should not have null or empty value.");
         }

         if (notExists != null && (notExists.getNodeValue() == null || notExists.getNodeValue().trim().isEmpty())) {
            throw new IllegalArgumentException("Not-Exists criteria is specified for fileGroup should not have null or empty value.");
         }

         if (condition != null && (condition.getNodeValue() == null || condition.getNodeValue().trim().isEmpty())) {
            throw new IllegalArgumentException(
               "Condition specified for criteria in fileGroup should not have null or empty value.Hint:: Either have \"or\" or \"and\" values."
            );
         }

         if (condition != null && !condition.getNodeValue().equalsIgnoreCase("or") && !condition.getNodeValue().equalsIgnoreCase("and")) {
            throw new IllegalArgumentException("Condition specified for criteria in fileGroup should have  valid values \"and\" or \"or\".");
         }
      }
   }
}
