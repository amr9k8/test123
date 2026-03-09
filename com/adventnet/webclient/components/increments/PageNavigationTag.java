package com.adventnet.webclient.components.increments;

import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.jsp.tagext.TagSupport;

public class PageNavigationTag extends TagSupport {
   protected long totalRecords = 0L;
   protected int recordsPerPage = 0;
   protected int totalPages;
   private long fromIndex = 0L;
   private long toIndex = 0L;
   protected Logger logger = Logger.getLogger(this.getClass().getName());
   protected String forwardTo = null;
   protected String pageNumberStr = null;
   protected int pageNumber = 1;
   protected String uniqueId = null;

   public void setTotalRecords(Long totalRecords) {
      this.totalRecords = totalRecords;
   }

   public void setRecordsPerPage(Integer recordsPerPage) {
      this.recordsPerPage = recordsPerPage;
   }

   public void setForwardTo(String forwardTo) {
      this.forwardTo = forwardTo;
   }

   public void setPageNumber(String pageNumberStr) {
      this.pageNumberStr = pageNumberStr;
   }

   public int doStartTag() {
      boolean isFirst = false;
      boolean isLast = false;
      HttpServletRequest request = (HttpServletRequest)this.pageContext.getRequest();
      this.logger.log(Level.FINEST, "Total Records => " + this.totalRecords);
      this.pageNumber = 1;
      if (this.pageNumberStr != null) {
         this.pageNumber = Integer.parseInt(this.pageNumberStr);
      }

      if (this.forwardTo == null) {
         this.forwardTo = request.getServletPath();
      }

      if (this.totalRecords == 0L) {
         this.pageNumber = 0;
         this.fromIndex = 0L;
         this.toIndex = 0L;
         isFirst = true;
         this.totalPages = 0;
      } else {
         this.totalPages = (int)this.totalRecords / this.recordsPerPage;
         if (this.totalRecords % this.recordsPerPage != 0L) {
            this.totalPages++;
         }

         if (this.pageNumber >= this.totalPages) {
            this.pageNumber = this.totalPages;
            isLast = true;
         }

         if (this.pageNumber <= 1) {
            this.pageNumber = 1;
            isFirst = true;
         }

         if (this.pageNumber >= 1) {
            this.fromIndex = (this.pageNumber - 1) * this.recordsPerPage + 1;
            this.toIndex = this.pageNumber * this.recordsPerPage;
            if (this.toIndex > this.totalRecords) {
               this.toIndex = this.totalRecords;
            }
         }
      }

      request.setAttribute("TOTAL_PAGES", this.totalPages + "");
      request.setAttribute("PAGE_NUMBER", this.pageNumber + "");
      request.setAttribute("IS_FIRST", new Boolean(isFirst));
      request.setAttribute("IS_LAST", new Boolean(isLast));
      request.setAttribute("FROM_INDEX", this.fromIndex + "");
      request.setAttribute("TO_INDEX", this.toIndex + "");
      request.setAttribute("RECORDS_PER_PAGE", this.recordsPerPage + "");
      request.setAttribute("TOTAL_RECORDS", this.totalRecords + "");
      if (this.getUniqueId() != null) {
         String forwardStr = this.forwardTo + (this.forwardTo.indexOf(63) > 0 ? "&" : "?") + "uniqueId=" + this.getUniqueId();
         request.setAttribute("FORWARD_TO", forwardStr);
      } else {
         request.setAttribute("FORWARD_TO", this.forwardTo);
      }

      return 1;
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
