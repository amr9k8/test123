package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.sym.adsm.common.server.reports.enrollment.EnrollHandler;
import com.adventnet.sym.adsm.common.webclient.reports.ReportBean;
import java.util.ArrayList;
import java.util.Hashtable;
import javax.servlet.http.HttpServletRequest;

public class ExportEnrollUtil {
   public static Integer enrollReportId = 104;
   public static Integer nonEnrollReportId = 105;
   public static final int PUSH_REG_REPORT_ID = 115;

   public static ArrayList getUsers(Boolean export, ReportBean bean, HttpServletRequest request) {
      ArrayList list = new ArrayList();

      try {
         Hashtable reportDet = new Hashtable();
         Integer reportId = (Integer)bean.get("reportId");
         Integer previousReportId = (Integer)bean.get("previousReportId");
         String isInit = request.getParameter("isInit");
         if ("true".equalsIgnoreCase(isInit)) {
            bean.set("domainList", new ArrayList());
         }

         if (reportId != null && !reportId.equals(previousReportId)) {
            bean.set("domainOUList", new Hashtable());
            bean.set("domains", new String[0]);
         }

         ADSSPReportUtil.fillDomainDetails(request, bean, reportDet);
         bean.set("previousReportId", reportId);
         String reportFilter = request.getParameter("reportFilter");
         if (reportFilter == null || reportFilter.equals("")) {
            reportFilter = "all";
         }

         request.setAttribute("reportFilter", reportFilter);
         reportDet.put("FILTER", reportFilter);
         String sortColumn = request.getParameter("sortColumn");
         if (sortColumn == null) {
            sortColumn = "SAM_ACCOUNT_NAME";
         }

         reportDet.put("SORT_COLUMN", sortColumn);
         reportDet.put("EXPORT", export);
         String startIndexStr = request.getParameter("FROM_INDEX");
         int startIndex = startIndexStr == null ? 0 : Integer.parseInt(startIndexStr);
         reportDet.put("START_INDEX", startIndex);
         String numOfObjectsStr = request.getParameter("RANGE");
         int numOfObjects = numOfObjectsStr == null ? 25 : Integer.parseInt(numOfObjectsStr);
         reportDet.put("NO_OF_OBJECTS", numOfObjects);
         String ascending = bean.getString("ascending");
         if (ascending == null) {
            ascending = "true";
         }

         reportDet.put("ASCENDING", Boolean.valueOf(ascending));
         String search = request.getParameter("search");
         String searchString = "";
         if (search != null && !search.equals("")) {
            searchString = search.substring(search.indexOf("(") + 1, search.lastIndexOf(")"));
            reportDet.put("SEARCH_STRING", searchString);
         }

         Boolean showNotified = request.getParameter("SHOW_NOTIFIED") != null ? Boolean.TRUE : Boolean.FALSE;
         reportDet.put("SHOW_NOTIFIED", showNotified);
         Long selectedEnrollmentTypes = request.getParameter("SELECTED_ENROLLMENT_TYPES") == null
            ? 2097152L
            : new Long(request.getParameter("SELECTED_ENROLLMENT_TYPES"));
         reportDet.put("SELECTED_ENROLLMENT_TYPES", selectedEnrollmentTypes);
         Boolean showPartiallyEnrolled = bean.get("SELECT_PARTIALLY_ENROLLED_USERS") == null
            ? Boolean.valueOf(request.getParameter("partiallyEnrolled"))
            : (Boolean)bean.get("SELECT_PARTIALLY_ENROLLED_USERS");
         Boolean showFullyEnrolled = bean.get("SELECT_FULLY_ENROLLED_USERS") == null
            ? Boolean.valueOf(request.getParameter("fullyEnrolled"))
            : (Boolean)bean.get("SELECT_FULLY_ENROLLED_USERS");
         if (!showPartiallyEnrolled && !showFullyEnrolled) {
            showFullyEnrolled = true;
            showPartiallyEnrolled = true;
         }

         reportDet.put("SELECT_PARTIALLY_ENROLLED_USERS", showPartiallyEnrolled);
         reportDet.put("SELECT_FULLY_ENROLLED_USERS", showFullyEnrolled);
         int records = 0;
         if (reportId.equals(enrollReportId)) {
            records = EnrollHandler.getEnrolledUsersCount(reportDet);
            if (records != 0) {
               list = EnrollHandler.getEnrolledUsersList(reportDet);
               request.setAttribute("attrList", EnrollHandler.ENROLL_COLUMNS);
               request.setAttribute("colList", EnrollHandler.ENROLL_COLUMNS_DISPLAY);
            }
         } else if (reportId.equals(nonEnrollReportId)) {
            records = EnrollHandler.getNonEnrolledUsersCount(reportDet);
            if (records != 0) {
               list = EnrollHandler.getNonEnrolledUsersList(reportDet);
               request.setAttribute("attrList", EnrollHandler.DEFAULT_COLUMNS);
               request.setAttribute("colList", EnrollHandler.DEFAULT_COLUMNS_DISPLAY);
            }
         } else {
            records = EnrollHandler.getPushRegisteredDevicesCount(reportDet);
            if (records != 0) {
               list = EnrollHandler.getPushRegisteredDevicesList(reportDet);
               request.setAttribute("attrList", EnrollHandler.PUSH_REG_DEVICE_COLUMNS);
               request.setAttribute("colList", EnrollHandler.PUSH_REG_DEVICE_COLUMNS_DISPLAY);
            }
         }

         request.setAttribute("Total_Records", records);
         request.setAttribute("searchString", searchString);
         request.setAttribute("sortColumn", sortColumn);
         request.setAttribute("SHOW_NOTIFIED", showNotified);
         request.setAttribute("SELECTED_ENROLLMENT_TYPES", selectedEnrollmentTypes);
      } catch (Exception var22) {
         var22.printStackTrace();
      }

      return list;
   }

   public static ArrayList getUsers(Hashtable props) {
      ArrayList list = new ArrayList();

      try {
         Integer reportId = Integer.parseInt((String)props.get("REPORT_ID"));
         String domainName = (String)props.get("DOMAIN_NAME");
         ArrayList ouList = (ArrayList)props.get("OU_LIST");
         Boolean showNotified = props.get("SHOW_NOTIFIED") != null ? Boolean.parseBoolean((String)props.get("SHOW_NOTIFIED")) : false;
         Hashtable reportDetails = new Hashtable();
         reportDetails.put("DOMAIN_NAME", domainName);
         reportDetails.put("OU_LIST", ouList);
         reportDetails.put("SHOW_NOTIFIED", showNotified);
         reportDetails.put("SORT_COLUMN", "SAM_ACCOUNT_NAME");
         reportDetails.put("EXPORT", true);
         reportDetails.put("ASCENDING", true);
         if (reportId.equals(enrollReportId)) {
            reportDetails.put("SELECT_FULLY_ENROLLED_USERS", props.get("SELECT_FULLY_ENROLLED_USERS"));
            reportDetails.put("SELECT_PARTIALLY_ENROLLED_USERS", props.get("SELECT_PARTIALLY_ENROLLED_USERS"));
            list = EnrollHandler.getEnrolledUsersList(reportDetails);
         } else if (reportId.equals(nonEnrollReportId)) {
            list = EnrollHandler.getNonEnrolledUsersList(reportDetails);
         } else if (reportId.equals(Integer.parseInt("115"))) {
            list = EnrollHandler.getPushRegisteredDevicesList(reportDetails);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return list;
   }
}
