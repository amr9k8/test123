package com.adventnet.tools.update.util;

import java.util.ArrayList;
import java.util.Properties;

public class Criteria {
   private ArrayList critList = new ArrayList();
   private ArrayList actionList = new ArrayList();
   private Properties props = new Properties();

   public void setProperties(Properties props) {
      this.props = props;
   }

   public Properties getProperties() {
      return this.props;
   }

   public boolean addCriterion(String critString, String action) {
      if (this.isValidCriteria(critString, action)) {
         if (!this.critList.contains(critString)) {
            this.critList.add(critString);
            this.actionList.add(action);
         }

         return true;
      } else {
         return false;
      }
   }

   public boolean isValidCriteria(String critString, String action) {
      return critString != null && action != null ? critString.indexOf("*") == critString.lastIndexOf("*") : false;
   }

   public void removeCriterion(String critString) {
      int index = this.critList.indexOf(critString);
      if (index != -1) {
         this.critList.remove(index);
         this.actionList.remove(index);
      }
   }

   public String getAction(String critString) {
      int index = this.critList.indexOf(critString);
      return index != -1 ? (String)this.actionList.get(index) : null;
   }

   public String[] getCriteriaList() {
      return this.critList.toArray(new String[0]);
   }

   public String[] getActionList() {
      return this.actionList.toArray(new String[0]);
   }

   @Override
   public String toString() {
      String str = "Criteria - ";

      for (int i = 0; i < this.critList.size(); i++) {
         str = str + "\n\t" + this.critList.get(i) + " : " + this.actionList.get(i);
      }

      return str;
   }
}
