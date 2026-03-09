package com.adventnet.tools.prevalent;

import java.util.ArrayList;

public class Group {
   private String name = null;
   private ArrayList subGroups = null;
   private String type = null;
   private String defaultSubGroupName = null;
   private ArrayList subGroupNames = null;

   public Group(String type) {
      this.type = type;
   }

   public void setName(String name) {
      this.name = name;
   }

   public String getName() {
      return this.name;
   }

   public void setDefaultSubGroupName(String name) {
      if (this.subGroupNames == null) {
         this.subGroupNames = new ArrayList();
      }

      this.subGroupNames.add(name);
      this.defaultSubGroupName = name;
   }

   public String getDefaultSubGroupName() {
      return this.defaultSubGroupName;
   }

   public String getType() {
      return this.type;
   }

   public void addSubGroup(SubGroup sgroup) {
      if (this.subGroups == null) {
         this.subGroups = new ArrayList();
      }

      this.subGroups.add(sgroup);
   }

   public ArrayList getSubGroups() {
      return this.subGroups;
   }

   public SubGroup getSubGroup(String name) {
      if (this.subGroups == null) {
         return null;
      } else {
         int size = this.subGroups.size();

         for (int i = 0; i < size; i++) {
            SubGroup sgrp = (SubGroup)this.subGroups.get(i);
            String grpName = sgrp.getName();
            if (grpName.equals(name)) {
               return sgrp;
            }
         }

         return null;
      }
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append(" Group Type: " + this.type);
      buf.append(" Group Name: " + this.name);
      int size = this.subGroups.size();

      for (int i = 0; i < size; i++) {
         System.out.println("The sub group:" + this.subGroups.get(i));
      }

      return buf.toString();
   }

   public void addSubGroupName(String name) {
      if (this.subGroupNames == null) {
         this.subGroupNames = new ArrayList();
      }

      if (!this.subGroupNames.contains(name)) {
         this.subGroupNames.add(name);
      }
   }

   public ArrayList getSelectedSubGroups() {
      return this.subGroupNames;
   }
}
