package com.adventnet.persistence.xml;

import java.util.ArrayList;

public class ParentChildrenMap {
   private ArrayList parentElementNames;
   private String elementName;
   private String masterTableName;
   private ArrayList childPCMs;
   private int useCaseType;
   private boolean groupingTag;
   private boolean singleFKNonPK;
   private boolean bdfk;

   void addParentElementName(String parentElementName) {
      if (this.parentElementNames == null) {
         this.parentElementNames = new ArrayList();
      }

      this.parentElementNames.add(parentElementName);
   }

   ArrayList getParentElementNames() {
      return this.parentElementNames;
   }

   void removeParentElementName(String parentElementName) {
      if (this.parentElementNames != null) {
         this.parentElementNames.remove(parentElementName);
      }
   }

   void setElementName(String elementName) {
      this.elementName = elementName;
   }

   public String getElementName() {
      return this.elementName;
   }

   void setMasterTableName(String tableName) {
      this.masterTableName = tableName;
   }

   public String getMasterTableName() {
      return this.masterTableName;
   }

   void addChildPCM(ParentChildrenMap childPCM) {
      if (this.childPCMs == null) {
         this.childPCMs = new ArrayList();
      }

      this.childPCMs.add(childPCM);
   }

   public ArrayList getChildPCMs() {
      return this.childPCMs;
   }

   void removeChildPCM(ParentChildrenMap pcm) {
      if (this.childPCMs != null) {
         this.childPCMs.remove(pcm);
      }
   }

   void removeAllChildPCMs() {
      this.childPCMs = null;
   }

   void setUseCaseType(int useCaseType) {
      this.useCaseType = useCaseType;
   }

   int getUseCaseType() {
      return this.useCaseType;
   }

   void setGroupingTag(boolean groupingTag) {
      this.groupingTag = groupingTag;
   }

   boolean isGroupingTag() {
      return this.groupingTag;
   }

   void setSingleFKNonPK(boolean singleFKNonPK) {
      this.singleFKNonPK = singleFKNonPK;
   }

   boolean isSingleFKNonPK() {
      return this.singleFKNonPK;
   }

   void setBdfk(boolean bdfk) {
      this.bdfk = bdfk;
   }

   boolean isBdfk() {
      return this.bdfk;
   }

   @Override
   public boolean equals(Object obj) {
      String eName = ((ParentChildrenMap)obj).getElementName();
      return this.getElementName().equals(eName);
   }

   public int hashcode() {
      return super.hashCode();
   }

   @Override
   public String toString() {
      StringBuffer buffer = new StringBuffer();
      buffer.append(System.getProperty("line.separator"));
      buffer.append("*********************************************************************************");
      buffer.append(System.getProperty("line.separator"));
      buffer.append("ParentChildrenMap:");
      buffer.append(System.getProperty("line.separator"));
      buffer.append("Element Name:");
      buffer.append(this.getElementName());
      buffer.append(System.getProperty("line.separator"));
      buffer.append("ParentElementNames:");
      buffer.append(this.getParentElementNames());
      buffer.append(System.getProperty("line.separator"));
      buffer.append("UseCaseType:");
      buffer.append(this.getUseCaseType());
      buffer.append(System.getProperty("line.separator"));
      buffer.append("Is grouping tag:");
      buffer.append(this.isGroupingTag());
      buffer.append(System.getProperty("line.separator"));
      buffer.append("Is singleFKNonPK :");
      buffer.append(this.isSingleFKNonPK());
      buffer.append(System.getProperty("line.separator"));
      buffer.append("Is bdfk :");
      buffer.append(this.isBdfk());
      buffer.append(System.getProperty("line.separator"));
      buffer.append("Child ParentChildrenMaps:");
      buffer.append(this.getChildPCMs());
      return buffer.toString();
   }
}
