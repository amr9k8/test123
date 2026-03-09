package com.adventnet.tools.prevalent;

import java.util.ArrayList;

public class SubGroup {
   private String name = null;
   private ArrayList prop = null;
   private String type = null;
   private ArrayList limitProp = null;
   private String subName = null;

   public SubGroup() {
      this.prop = new ArrayList();
      this.limitProp = new ArrayList();
   }

   public void setName(String subName) {
      this.subName = subName;
   }

   public String getName() {
      return this.subName;
   }

   public void setProperty(String name, String value) {
      this.setProperty(name, value, null);
   }

   public void setProperty(String name, String value, String limit) {
      this.prop.add(name);
      this.prop.add(value);
      if (limit != null) {
         this.prop.add(limit);
      }
   }

   public ArrayList getProperties() {
      return this.prop;
   }

   public void setLimitProperty(String name, String value) {
      this.setLimitProperty(name, value, null);
   }

   public void setLimitProperty(String name, String value, String limit) {
      this.limitProp.add(name);
      this.limitProp.add(value);
      if (limit != null) {
         this.limitProp.add(limit);
      }
   }

   public ArrayList getLimitProperties() {
      return this.limitProp;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append(" SubGroup Name: " + this.name);
      buf.append(" SubGroup Properties: " + this.prop);
      buf.append(" SubGroup Properties: " + this.limitProp);
      return buf.toString();
   }
}
