package com.adventnet.webclient.components.tree;

import javax.servlet.jsp.tagext.TagData;
import javax.servlet.jsp.tagext.TagExtraInfo;
import javax.servlet.jsp.tagext.VariableInfo;

public class BaseTreeTEI extends TagExtraInfo {
   protected String[] attrlist = new String[]{"DISPLAY_NAME", "ACTION_LINK", "IMAGE_ICON", "TARGET", "NODEID", "NODE_LEVEL"};

   public VariableInfo[] getVariableInfo(TagData data) {
      VariableInfo[] varList = new VariableInfo[this.attrlist.length];

      for (int i = 0; i < this.attrlist.length; i++) {
         varList[i] = new VariableInfo(this.attrlist[i], "String", true, 0);
      }

      return varList;
   }
}
