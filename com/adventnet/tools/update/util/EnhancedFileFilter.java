package com.adventnet.tools.update.util;

import java.util.Properties;

public class EnhancedFileFilter {
   private Criteria crit = null;
   private String[] filterCrit = null;
   private String[] action = null;
   private Properties critProps = null;

   public void setCriteria(Criteria crit) {
      if (crit != null) {
         this.crit = crit;
         this.filterCrit = crit.getCriteriaList();
         this.action = crit.getActionList();
         this.critProps = crit.getProperties();
      }
   }

   public Criteria getCriteria() {
      return this.crit;
   }

   public boolean accept(String fileToFilter) {
      boolean retValue = true;
      if (this.crit == null) {
         return true;
      } else {
         int noOfCrit = this.filterCrit.length;
         boolean matched = false;

         for (int i = 0; i < noOfCrit; i++) {
            String crit = this.filterCrit[i];
            int index = crit.indexOf("*");
            if (index == -1) {
               matched = fileToFilter.equals(crit);
            } else {
               matched = fileToFilter.startsWith(crit.substring(0, index)) && fileToFilter.endsWith(crit.substring(index + 1, crit.length()));
            }

            if (matched) {
               retValue = this.getReturnValue(this.action[i]);
               break;
            }
         }

         this.log("Filtering : [ " + fileToFilter + " ] - " + retValue);
         return retValue;
      }
   }

   private boolean getReturnValue(String action) {
      if (action.equals("ACCEPT")) {
         return true;
      } else if (action.equals("REJECT")) {
         return false;
      } else {
         System.err.println("UNKNOWN ACTION [ " + action + " ] SPECIFIED");
         return false;
      }
   }

   private void log(String message) {
   }
}
