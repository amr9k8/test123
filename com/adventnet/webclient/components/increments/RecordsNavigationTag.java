package com.adventnet.webclient.components.increments;

import java.util.ArrayList;
import java.util.List;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.servlet.jsp.tagext.TagSupport;

public class RecordsNavigationTag extends TagSupport {
   private long totalRecords;
   private String optionsVar;
   private long fromIndex = 1L;
   private long toIndex;
   private String forwardTo = null;
   protected String uniqueId = null;

   public void setTotalRecords(Long totalRecords) {
      this.totalRecords = totalRecords;
   }

   public void setOptionsList(String optionsVar) {
      this.optionsVar = optionsVar;
   }

   public void setFromIndex(Long fromIndex) {
      this.fromIndex = fromIndex;
   }

   public void setToIndex(Long toIndex) {
      this.toIndex = toIndex;
   }

   public void setForwardTo(String forwardTo) {
      this.forwardTo = forwardTo;
   }

   public int doStartTag() {
      HttpServletRequest request = (HttpServletRequest)this.pageContext.getRequest();
      HttpSession session = this.pageContext.getSession();
      if (this.forwardTo == null) {
         this.forwardTo = request.getServletPath();
      }

      List optionsList = null;
      if (this.optionsVar != null) {
         optionsList = (List)this.pageContext.findAttribute(this.optionsVar);
      } else {
         ArrayList vect = new ArrayList();

         for (long i = 25L; i <= 125L; i += 25L) {
            vect.add(i + "");
         }

         optionsList = vect;
      }

      String currentOption = (String)request.getAttribute("PREVIOUS_SELECTED_RANGE");
      if (currentOption == null) {
         currentOption = this.toIndex - this.fromIndex + 1L + "";
      }

      if (!optionsList.contains(currentOption + "")) {
         optionsList.add(currentOption + "");
      }

      boolean isFirst = false;
      boolean isLast = false;
      if (this.fromIndex == 1L) {
         isFirst = true;
      }

      if (this.toIndex == this.totalRecords) {
         isLast = true;
      }

      request.setAttribute("TOTAL_RECORDS", this.totalRecords + "");
      request.setAttribute("FROM_INDEX", this.fromIndex + "");
      request.setAttribute("TO_INDEX", this.toIndex + "");
      request.setAttribute("IS_FIRST", new Boolean(isFirst));
      request.setAttribute("IS_LAST", new Boolean(isLast));
      request.setAttribute("OPTIONS_LIST", optionsList);
      request.setAttribute("RANGE_VALUE", currentOption);
      if (this.getUniqueId() != null) {
         request.setAttribute("FORWARD_TO", this.forwardTo + "?uniqueId=" + this.getUniqueId());
      } else {
         request.setAttribute("FORWARD_TO", this.forwardTo);
      }

      return 1;
   }

   public int doEndTag() {
      return 6;
   }

   public String getKey() {
      return this.uniqueId != null ? this.uniqueId : "";
   }

   public String getUniqueId() {
      return this.uniqueId;
   }

   public void setUniqueId(String uniqueIdArg) {
      this.uniqueId = uniqueIdArg;
   }
}
