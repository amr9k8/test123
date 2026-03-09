package com.adventnet.tools.prevalent;

import java.io.Serializable;
import java.util.ArrayList;

public class Component implements Serializable {
   private static final long serialVersionUID = 3487495895819000L;
   private String name = null;
   private ArrayList prop = null;
   private ArrayList limitProp = null;
   private ArrayList groups = null;

   public Component() {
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

   public void addGroup(Group group) {
      if (this.groups == null) {
         this.groups = new ArrayList();
      }

      this.groups.add(group);
   }

   public ArrayList getGroups() {
      return this.groups;
   }

   public ArrayList getProperties() {
      return this.prop;
   }

   public ArrayList getLimitProperties() {
      return this.limitProp;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append(" Component Name: " + this.name);
      buf.append(" Component Properties: " + this.prop);
      buf.append(" Component Groups: " + this.groups);
      return buf.toString();
   }
}
