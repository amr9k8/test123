package com.adventnet.db.persistence.metadata.parser;

import com.adventnet.db.persistence.metadata.TableDefinition;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DDErrorInfo implements Serializable {
   private static final long serialVersionUID = 1L;
   private List<DDErrorInfo.DDExceptionInfo> exceptions = new ArrayList<>();
   private List<DDErrorInfo.DDWarningInfo> warnings = new ArrayList<>();
   private Map<ValidationsCodeStore, ArrayList<DDErrorInfo.DDWarningInfo>> warningInfoMap = new HashMap<>();
   private DDErrorInfo.DDExceptionInfo ddExceptionInfo;
   private DDErrorInfo.DDWarningInfo ddWarningInfo;

   public void addException(String exceptionDesc, TableDefinition td, String searchTerm, String solution) {
      this.ddExceptionInfo = new DDErrorInfo.DDExceptionInfo();
      if (td != null) {
         this.ddExceptionInfo.exception = exceptionDesc;
         this.ddExceptionInfo.exceptionSearchTerm = searchTerm;
         this.ddExceptionInfo.exceptionTableName = td.getTableName();
         this.ddExceptionInfo.exceptionSolution = solution;
         this.exceptions.add(this.ddExceptionInfo);
      } else if (td == null && exceptionDesc != null) {
         String[] vals = exceptionDesc.split(";");
         String line = vals[1].substring(vals[1].indexOf("Line") + 4, vals[1].length()).trim();

         for (int ind = 0; ind < 3; ind++) {
            exceptionDesc = exceptionDesc.replace(vals[ind], "");
         }

         exceptionDesc = exceptionDesc.replaceAll(";", "");
         this.ddExceptionInfo.exception = exceptionDesc;
         this.ddExceptionInfo.exceptionSearchTerm = line;
         this.ddExceptionInfo.exceptionSolution = solution;
         this.exceptions.add(this.ddExceptionInfo);
      }
   }

   public void addWarning(String warningDesc, TableDefinition td, String searchTerm, String columnName, ValidationsCodeStore code, String solution) {
      this.ddWarningInfo = new DDErrorInfo.DDWarningInfo();
      this.ddWarningInfo.warning = warningDesc;
      this.ddWarningInfo.warningSearchTerm = searchTerm;
      this.ddWarningInfo.warningTableName = td.getTableName();
      this.ddWarningInfo.warningColumnName = columnName;
      this.ddWarningInfo.warningSolution = solution;
      this.ddWarningInfo.warningCode = code;
      this.warnings.add(this.ddWarningInfo);
      if (!this.warningInfoMap.containsKey(code)) {
         ArrayList<DDErrorInfo.DDWarningInfo> warnInfoList = new ArrayList<>();
         warnInfoList.add(this.ddWarningInfo);
         this.warningInfoMap.put(code, warnInfoList);
      } else {
         this.warningInfoMap.get(code).add(this.ddWarningInfo);
      }
   }

   public List<DDErrorInfo.DDExceptionInfo> getExceptions() {
      return Collections.unmodifiableList(this.exceptions);
   }

   public List<DDErrorInfo.DDWarningInfo> getWarnings() {
      return Collections.unmodifiableList(this.warnings);
   }

   public Map<ValidationsCodeStore, ArrayList<DDErrorInfo.DDWarningInfo>> getWarning() {
      return Collections.unmodifiableMap(this.warningInfoMap);
   }

   public List<DDErrorInfo.DDWarningInfo> getWarning(ValidationsCodeStore code) {
      return this.warningInfoMap.get(code);
   }

   public class DDExceptionInfo {
      private String exception;
      private String exceptionSearchTerm;
      private String exceptionTableName;
      private String exceptionSolution;
      private int exceptionLineNumber;

      public String getException() {
         return this.exception;
      }

      public String getExceptionSearchTerm() {
         return this.exceptionSearchTerm;
      }

      public String getExceptionTableName() {
         return this.exceptionTableName;
      }

      public String getExceptionSolution() {
         return this.exceptionSolution;
      }

      public int getExceptionLineNumber() {
         return this.exceptionLineNumber;
      }

      public void setExceptionLineNumber(int exceptionLineNumber) {
         this.exceptionLineNumber = exceptionLineNumber;
      }
   }

   public class DDWarningInfo {
      private String warning;
      private String warningSearchTerm;
      private String warningTableName;
      private String warningColumnName;
      private String warningSolution;
      private int warningLineNumber;
      private ValidationsCodeStore warningCode;

      public String getWarning() {
         return this.warning;
      }

      public String getWarningSearchTerm() {
         return this.warningSearchTerm;
      }

      public String getWarningSolution() {
         return this.warningSolution;
      }

      public String getWarningTableName() {
         return this.warningTableName;
      }

      public String getWarningColumnName() {
         return this.warningColumnName;
      }

      public int getWarningLineNumber() {
         return this.warningLineNumber;
      }

      public void setWarningLineNumber(int warningLineNumber) {
         this.warningLineNumber = warningLineNumber;
      }

      public ValidationsCodeStore getWarningCode() {
         return this.warningCode;
      }
   }
}
