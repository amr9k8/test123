package com.adventnet.webclient.components.increments;

import javax.servlet.jsp.tagext.TagData;
import javax.servlet.jsp.tagext.TagExtraInfo;
import javax.servlet.jsp.tagext.VariableInfo;

public class RecordsNavigationTEI extends TagExtraInfo {
   public VariableInfo[] getVariableInfo(TagData data) {
      return new VariableInfo[]{
         new VariableInfo("TOTAL_RECORDS", "String", true, 0),
         new VariableInfo("FROM_INDEX", "String", true, 0),
         new VariableInfo("TO_INDEX", "String", true, 0),
         new VariableInfo("OPTIONS_LIST", "java.util.List", true, 0),
         new VariableInfo("IS_FIRST", "Boolean", true, 0),
         new VariableInfo("IS_LAST", "Boolean", true, 0),
         new VariableInfo("FORWARD_TO", "String", true, 0)
      };
   }
}
