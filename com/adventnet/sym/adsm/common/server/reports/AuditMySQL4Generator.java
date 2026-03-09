package com.adventnet.sym.adsm.common.server.reports;

import java.util.Hashtable;

public class AuditMySQL4Generator extends AuditQueryGenerator {
   @Override
   public String generateQuery(String reportType, Hashtable inputHash) {
      return "NOTIFICATION".equalsIgnoreCase(reportType) ? this.notifyAuditQuery(reportType, inputHash) : this.actionAuditQuery(reportType, inputHash);
   }

   public String actionAuditQuery(String actionType, Hashtable inputHash) {
      String sq = null;

      try {
         sq = super.generateQuery(actionType, inputHash);
         String sortColumn = (String)inputHash.get("SORT_COLUMN");
         if (sortColumn != null && !"NO_OF_ATTEMPT".equalsIgnoreCase(sortColumn)) {
            boolean ascending = (Boolean)inputHash.get("ASCENDING");
            sq = this.addSortColumn(sq, sortColumn, ascending);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return sq;
   }

   public String notifyAuditQuery(String actionType, Hashtable inputHash) {
      String sq = null;

      try {
         sq = super.generateQuery(actionType, inputHash);
         String sortColumn = (String)inputHash.get("SORT_COLUMN");
         if (sortColumn != null && !"TRIGGERED_TIME".equalsIgnoreCase(sortColumn)) {
            boolean ascending = (Boolean)inputHash.get("ASCENDING");
            sq = this.addSortColumn(sq, sortColumn, ascending);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return sq;
   }
}
