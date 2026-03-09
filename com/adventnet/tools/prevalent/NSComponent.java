package com.adventnet.tools.prevalent;

import java.io.Serializable;
import java.util.ArrayList;

public class NSComponent implements Serializable {
   private static final long serialVersionUID = 3487495895819444L;
   private String name = null;
   private ArrayList prop = null;
   private ArrayList groups = null;
   private ArrayList limitProp = null;

   public NSComponent() {
      this.prop = new ArrayList();
      this.limitProp = new ArrayList();
   }

   public void setName(String name) {
      this.name = name;
   }

   public String getName() {
      return this.name;
   }

   public void setProperty(String name, String value) {
      this.setProperty(name, value, null);
   }

   public void setProperty(String name, String value, String state) {
      this.prop.add(name);
      this.prop.add(value);
      if (state != null) {
         this.prop.add(state);
      }
   }

   public ArrayList getProperties() {
      return this.prop;
   }

   public void addGroup(Group group) {
      if (this.groups == null) {
         this.groups = new ArrayList();
      }

      this.groups.add(group);
   }

   public void setLimitProperty(String name, String value) {
      this.setLimitProperty(name, value, null);
   }

   public void setLimitProperty(String name, String value, String state) {
      this.limitProp.add(name);
      this.limitProp.add(value);
      if (state != null) {
         this.limitProp.add(state);
      }
   }

   public ArrayList getLimitProperties() {
      return this.limitProp;
   }

   public ArrayList getGroups() {
      return this.groups;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append(" NSComponent Name: " + this.name);
      buf.append(" NSComponent Properties: " + this.prop);
      buf.append(" NSComponent Groups: " + this.groups);
      return buf.toString();
   }
}
