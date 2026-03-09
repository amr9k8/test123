package com.adventnet.webclient.components.increments;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

public class RecordsNavigationAction extends Action {
   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      long fromIndex = 1L;
      long toIndex = 1L;
      long totalRecords = 1L;
      long currentOption = 25L;
      boolean imageClicked = false;
      String currentFileName = request.getParameter("fileName");
      String onSelect = request.getParameter("OnSelect");
      String fromIndexStr = request.getParameter("fromIndex");
      if (fromIndexStr != null) {
         fromIndex = Long.parseLong(fromIndexStr);
      }

      String toIndexStr = request.getParameter("toIndex");
      if (toIndexStr != null) {
         toIndex = Long.parseLong(toIndexStr);
      }

      String totalRecordsStr = request.getParameter("totalRecords");
      if (totalRecordsStr != null) {
         totalRecords = Long.parseLong(totalRecordsStr);
      }

      String currentOptionStr = request.getParameter("currentOption");
      if (currentOptionStr != null) {
         currentOption = Long.parseLong(currentOptionStr);
         if (request.getParameter("next.x") != null) {
            fromIndex = toIndex + 1L;
            toIndex = fromIndex + currentOption - 1L;
            imageClicked = true;
         } else if (request.getParameter("previous.x") != null) {
            toIndex = fromIndex - 1L;
            fromIndex = toIndex - currentOption + 1L;
            imageClicked = true;
         } else if (request.getParameter("first.x") != null) {
            fromIndex = 1L;
            toIndex = fromIndex + currentOption - 1L;
            imageClicked = true;
         } else if (request.getParameter("last.x") != null) {
            toIndex = totalRecords;
            fromIndex = totalRecords - currentOption + 1L;
            imageClicked = true;
         } else if (onSelect.equals("true")) {
            toIndex = fromIndex + currentOption - 1L;
         }
      }

      if (fromIndex < 1L) {
         fromIndex = 1L;
      }

      if (toIndex > totalRecords) {
         toIndex = totalRecords;
      }

      if ((fromIndex == 1L || toIndex == totalRecords) && toIndex - fromIndex + 1L < currentOption && imageClicked) {
         request.setAttribute("PREVIOUS_SELECTED_RANGE", currentOption + "");
      }

      request.setAttribute("FROM_INDEX", fromIndex + "");
      request.setAttribute("TO_INDEX", toIndex + "");
      return new ActionForward(currentFileName);
   }
}
