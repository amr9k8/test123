package com.manageengine.ads.fw.logparser.parser.beans;

public class AttributeBean {
   private Integer groupNumber = null;
   private String groupName = null;
   private String groupType = null;
   private String groupValue = null;

   public AttributeBean(Integer groupNumber, String groupName) {
      this.groupNumber = groupNumber;
      this.groupName = groupName;
   }

   public String getGroupName() {
      return this.groupName;
   }

   public Integer getGroupNumber() {
      return this.groupNumber;
   }

   public void setGroupNumber(Integer groupNumber) {
      this.groupNumber = groupNumber;
   }

   public void setGroupName(String groupName) {
      this.groupName = groupName;
   }

   public String getGroupType() {
      return this.groupType;
   }

   public void setGroupType(String groupType) {
      this.groupType = groupType;
   }

   public String getGroupValue() {
      return this.groupValue;
   }

   public void setGroupValue(String groupValue) {
      this.groupValue = groupValue;
   }
}
