package com.adventnet.webclient.components.increments;

import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

public class PageNavigationAction extends Action {
   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      Logger logger = Logger.getLogger(this.getClass().getName());
      logger.log(Level.FINEST, "Execute method in PageAction invoked");
      String totalPages = request.getParameter("totalPages");
      String pageNumberStr = request.getParameter("pageNumber");
      String recordsPerPage = request.getParameter("recordsPerPage");
      String totalRecordsStr = request.getParameter("totalRecords");
      int total = Integer.parseInt(totalPages);
      int pageNumber = Integer.parseInt(pageNumberStr);
      int records = Integer.parseInt(recordsPerPage);
      long totalRecords = Long.parseLong(totalRecordsStr);
      if (request.getParameter("next.x") != null) {
         if (pageNumber < total) {
            pageNumber++;
         }
      } else if (request.getParameter("previous.x") != null) {
         if (pageNumber > 1) {
            pageNumber--;
         }
      } else if (request.getParameter("first.x") != null) {
         pageNumber = 1;
      } else if (request.getParameter("last.x") != null) {
         pageNumber = total;
      }

      long fromIndex = 0L;
      long toIndex = 0L;
      if (pageNumber >= 1) {
         fromIndex = (pageNumber - 1) * records + 1;
         toIndex = pageNumber * records;
         if (pageNumber >= total) {
            toIndex = totalRecords;
         }
      }

      request.setAttribute("PAGE_NUMBER", pageNumber + "");
      request.setAttribute("FROM_INDEX", fromIndex + "");
      request.setAttribute("TO_INDEX", toIndex + "");
      String currentFileName = request.getParameter("fileName");
      return new ActionForward(currentFileName);
   }
}
