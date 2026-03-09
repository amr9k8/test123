package com.adventnet.sym.adsm.common.webclient.api;

import com.adventnet.sym.adsm.common.server.admin.SearchProfileHandler;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.common.webclient.admin.SearchListener;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import com.adventnet.sym.adsm.common.webclient.util.PhotoUpload;
import com.manageengine.ads.fw.i18n.I18NUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONObject;

public class EmployeeSearch extends DispatchAction {
   Logger out = Logger.getLogger("ADSLogger");

   public ActionForward getSearchBox(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      String forward = null;
      JSONObject searchBoxParams = new JSONObject();
      String requestType = request.getParameter("REQUEST_TYPE");

      try {
         this.out.log(Level.INFO, "Inside GetEmployeeSearch Class -> fetchEmployeeSearchBox method");
         String localeString = request.getParameter("LOCALE");
         String isProductUser = request.getParameter("IS_PRODUCT_USER");
         String criteria = request.getParameter("ISLOGGED");
         Long spId = 1L;
         Long isSPEnOnLogonPage = 0L;
         Boolean isSPEnabled = SearchProfileHandler.getInstance().isSearchProfileEnabled(spId);
         boolean isModLicensed = LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate");
         if (isSPEnabled && isModLicensed) {
            String[] tabs = SearchProfileHandler.supportedObjClass;
            String[] tabText = SearchProfileHandler.supportedObjTxt;
            Hashtable props = SearchProfileHandler.getInstance().getSearchProfileDetails(spId);
            isSPEnOnLogonPage = new Long((String)props.get("SHOW_ON_LOGIN_PAGE"));
            if ("AnonymousAccess".equalsIgnoreCase(criteria) && isSPEnOnLogonPage.equals(1L) || "AuthenticatedAccess".equalsIgnoreCase(criteria)) {
               request.setAttribute("ES_PROPS", props);
               if (requestType != null && requestType.equals("JSON")) {
                  searchBoxParams.put("ES_TABS", tabs);
                  searchBoxParams.put("ES_TABTEXT", tabText);
                  searchBoxParams.put("ES_PROPS", props);
                  searchBoxParams.put("IS_PRODUCT_USER", isProductUser);
                  searchBoxParams.put("LOCALE", localeString);
                  JSONArray searchBoxDetails = getSearchBoxDetails(searchBoxParams, request);
                  CommonUtil.setResponseText(response, searchBoxDetails.toString());
                  return null;
               }

               forward = "employeeSearchBox";
               request.setAttribute("ES_TABS", tabs);
               request.setAttribute("ES_TABTEXT", tabText);
            }
         }

         request.setAttribute("IS_PRODUCT_USER", isProductUser);
         request.setAttribute("LOCALE", localeString);
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return mapping.findForward(forward);
   }

   public ActionForward getSearchResult(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      this.out.log(Level.INFO, "Inside GetEmployeeSearch Class -> fetchEmployeeSearchResult method");
      Long spId = 1L;
      String forward = "employeeSearchResult";
      String requestType = request.getParameter("REQUEST_TYPE");

      try {
         String locale = request.getParameter("locale");
         String action = request.getParameter("actionId");
         if (action == null) {
            action = "showList";
         }

         SearchListener listener = new SearchListener();
         if (action.equalsIgnoreCase("Search")) {
            listener.init(request);
            listener.start(request);
            listener.controlUI(response.getWriter());
            action = "showList";
            listener.setReportRows(request);
         } else if (action.equalsIgnoreCase("showList")) {
            String generationID = request.getParameter("genID");
            listener.setGenerationId(Long.parseLong(generationID));
            listener.setReportRows(request);
         }

         String range = request.getParameter("RANGE");
         String searchBy = request.getParameter("searchBy");
         String searchType = request.getParameter("searchType");
         String searchString = request.getParameter("searchString");
         String isProductUser = request.getParameter("IS_PRODUCT_USER");
         String helpPath = request.getParameter("HELP_PATH");
         String enableOUChart = request.getParameter("ENABLE_OU_CHART");
         String disablePhoto = request.getParameter("DISABLE_PHOTO");
         request.setAttribute("GENERATION_ID", listener.getGenerationId());
         Hashtable searchProfile = SearchProfileHandler.getInstance().getSearchProfileDetails(spId);
         request.setAttribute("ENABLE_OU_CHART", enableOUChart != null ? enableOUChart : searchProfile.get("ENABLE_OU_CHART"));
         request.setAttribute("DISABLE_PHOTO", disablePhoto != null ? disablePhoto : searchProfile.get("DISABLE_PHOTO"));
         request.setAttribute("action", action);
         request.setAttribute("IS_PRODUCT_USER", isProductUser);
         request.setAttribute("searchBy", searchBy);
         request.setAttribute("searchType", searchType);
         request.setAttribute("searchString", searchString);
         request.setAttribute("range", range == null ? "25" : range);
         request.setAttribute("LOCALE", locale);
         if (requestType != null && requestType.equals("JSON")) {
            JSONObject searchResultDetails = getSearchResultDetails(request);
            searchResultDetails.put("searchBy", StrUtil.encodeURIComponent(searchBy));
            searchResultDetails.put("searchType", StrUtil.encodeURIComponent(searchType));
            searchResultDetails.put("searchString", StrUtil.encodeURIComponent(searchString));
            CommonUtil.setResponseText(response, searchResultDetails.toString());
            request.setAttribute("searchResult", searchResultDetails);
            return null;
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return mapping.findForward(forward);
   }

   public static JSONArray getSearchBoxDetails(JSONObject searchBoxParams, HttpServletRequest request) {
      JSONArray searchBoxDetails = new JSONArray();

      try {
         Locale locale = I18NUtil.getLocale(searchBoxParams.optString("LOCALE", null));
         String isProductUser = searchBoxParams.optString("IS_PRODUCT_USER", null);
         locale = isProductUser != null ? locale : ResourceBundleMgr.getInstance().getClientLocale(1L, request);
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
         String[] tabs = (String[])searchBoxParams.get("ES_TABS");
         String[] tabText = (String[])searchBoxParams.get("ES_TABTEXT");
         Hashtable props = (Hashtable)request.getAttribute("ES_PROPS");

         for (int i = 0; i < tabs.length; i++) {
            JSONObject objDet = new JSONObject();
            objDet.put("tabName", tabs[i]);
            objDet.put("tabText", rb.getString(tabText[i]));
            Properties tabDetails = (Properties)props.get(tabs[i]);
            String isObjEn = (String)tabDetails.get("IS_OBJECT_ENABLED");
            objDet.put("showTab", false);
            if (isObjEn.equals("1")) {
               objDet.put("showTab", true);
               JSONArray selAttDetails = new JSONArray();
               ArrayList selAttDet = (ArrayList)tabDetails.get("SEL_SEA_CRIS_DET");

               for (int j = 0; j < selAttDet.size(); j++) {
                  JSONObject attDetails = new JSONObject();
                  Properties prop = (Properties)selAttDet.get(j);
                  attDetails.put("attID", (Integer)prop.get("ATTRIB_ID"));
                  attDetails.put("attDispName", rb.getString((String)prop.get("ATTRIB_DISP_NAME")));
                  attDetails.put("attName", tabs[i] + "_" + (Integer)prop.get("ATTRIB_ID"));
                  selAttDetails.put(j, attDetails);
               }

               objDet.put("attrDetails", selAttDetails);
            }

            searchBoxDetails.put(i, objDet);
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return searchBoxDetails;
   }

   public static JSONObject getSearchResultDetails(HttpServletRequest request) {
      JSONObject searchResultDetails = new JSONObject();
      JSONArray tabDetails = new JSONArray();
      JSONArray title = new JSONArray();

      try {
         Boolean isEmpSearchEnabled = SearchProfileHandler.getInstance().isSearchProfileEnabled(1L);
         String showEmpSearchLogin = SearchProfileHandler.getInstance().getReqValues("SHOW_ON_LOGIN_PAGE", 1L);
         String[] tabs = SearchProfileHandler.supportedObjClass;
         String[] tabText = SearchProfileHandler.supportedObjTxt;
         Hashtable searchProfile = SearchProfileHandler.getInstance().getSearchProfileDetails(1L);
         String isProductUser = (String)request.getAttribute("IS_PRODUCT_USER");
         Locale locale = I18NUtil.getLocale((String)request.getAttribute("LOCALE"));
         locale = isProductUser != null ? locale : ResourceBundleMgr.getInstance().getClientLocale(request);
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
         int totalRecords = request.getParameter("TOTAL_RECORDS") != null ? Integer.parseInt(request.getParameter("TOTAL_RECORDS")) : 0;
         Properties objectCounts = (Properties)request.getAttribute("objCounts");
         int count = 0;
         int startIndex = 0;
         if (objectCounts != null) {
            for (int k = 0; k < tabs.length; k++) {
               JSONObject tabParams = new JSONObject();
               tabParams.put("tabName", rb.getString(tabText[k]));
               tabParams.put("tabId", tabs[k]);
               int objCount = (Integer)objectCounts.get(tabs[k]);
               tabParams.put("objCount", objCount);
               if (objCount != 0) {
                  tabParams.put("startIndexNo", startIndex);
                  if (request.getParameter("ACTIVE_TAB") != null && request.getParameter("ACTIVE_TAB").equals(tabs[k])) {
                     tabParams.put("active", true);
                  } else if (request.getParameter("ACTIVE_TAB") == null && count == 0) {
                     tabParams.put("active", true);
                  }

                  if (totalRecords == 0 && count == 0) {
                     totalRecords = objCount;
                  }

                  startIndex += objCount;
                  tabDetails.put(count, tabParams);
                  count++;
               }
            }
         }

         Hashtable result = (Hashtable)request.getAttribute("result");
         Long isPhotoDisabled = request.getAttribute("DISABLE_PHOTO") != null ? new Long((String)request.getAttribute("DISABLE_PHOTO")) : 0L;
         int range = Integer.parseInt((String)request.getAttribute("range"));
         Boolean showResult = false;
         if (result != null && !result.isEmpty()) {
            showResult = true;
         }

         int totalPages = totalRecords / range + (totalRecords % range != 0 ? 1 : 0);
         searchResultDetails.put("totalPages", totalPages);
         searchResultDetails.put("showResult", showResult);
         searchResultDetails.put("genId", String.valueOf(request.getAttribute("GENERATION_ID")));
         searchResultDetails.put(
            "isOUChartEnabled", request.getAttribute("ENABLE_OU_CHART") != null ? new Long((String)request.getAttribute("ENABLE_OU_CHART")) : 0L
         );
         searchResultDetails.put("isPhotoDisabled", isPhotoDisabled == 1L);
         searchResultDetails.put("action", (String)request.getAttribute("action"));
         searchResultDetails.put("isProductUser", isProductUser);
         searchResultDetails.put("searchBy", (String)request.getAttribute("searchBy"));
         searchResultDetails.put("searchType", (String)request.getAttribute("searchType"));
         searchResultDetails.put("searchString", (String)request.getAttribute("searchString"));
         searchResultDetails.put("pageNumber", request.getParameter("PAGE_NUMBER") != null ? request.getParameter("PAGE_NUMBER") : 1);
         searchResultDetails.put("range", range);
         searchResultDetails.put("recordsCount", totalRecords);
         searchResultDetails.put("totalRecords", request.getAttribute("recordsCount") != null ? (Integer)request.getAttribute("recordsCount") : 0);
         searchResultDetails.put("fromIndex", request.getParameter("FROM_INDEX") != null ? request.getParameter("FROM_INDEX") : 1);
         searchResultDetails.put(
            "toIndex", request.getParameter("TO_INDEX") != null ? request.getParameter("TO_INDEX") : totalRecords < range ? totalRecords : range
         );
         searchResultDetails.put("startIndex", request.getParameter("START_INDEX") != null ? request.getParameter("START_INDEX") : 1);
         searchResultDetails.put("sortIndex", request.getParameter("sortIndex") != null ? request.getParameter("sortIndex") : 0);
         searchResultDetails.put("ascending", request.getParameter("ascending") != null ? request.getParameter("ascending") : true);
         searchResultDetails.put("tabs", tabDetails);
         searchResultDetails.put("isEnabled", isEmpSearchEnabled);
         searchResultDetails.put("showOnLogin", showEmpSearchLogin);
         ArrayList objClasses = (ArrayList)request.getAttribute("objClasses");
         if (objClasses != null && isEmpSearchEnabled) {
            for (int i = 0; i < objClasses.size(); i++) {
               JSONArray employeeDisplayDetails = new JSONArray();
               String obj = (String)objClasses.get(i);
               Properties props = (Properties)result.get(obj);
               ArrayList objRes = (ArrayList)props.get("RESULT");
               Hashtable multipleValuesSids = (Hashtable)props.get("multipleValuesSids");

               for (int j = 0; j < objRes.size(); j++) {
                  JSONArray objDisplayDetails = new JSONArray();
                  JSONObject objParams = new JSONObject();
                  Hashtable hash = (Hashtable)objRes.get(j);
                  String dn = (String)hash.get("adssp.xml.attributedetails.dn");
                  String htmlEspDN = ClientUtil.htmlEscape(dn);
                  String objGUID = (String)hash.get("adssp.xml.attributedetails.guid");
                  String domName = (String)hash.get("adssp.xml.attributedetails.domainName");
                  Properties objDet = (Properties)searchProfile.get(obj);
                  String userMail = "-";
                  String userMobile = "-";
                  objParams.put("domainName", domName);
                  objParams.put("objGUID", objGUID);
                  objParams.put("dn", dn);
                  if (!isPhotoDisabled.equals(1L)) {
                     String photoFormat = PhotoUpload.photoFormat;
                     String photoPath = PhotoUpload.photoPath + objGUID + photoFormat;
                     File photoFile = new File(photoPath);
                     Boolean photoExist = photoFile.exists();
                     if (photoExist) {
                        photoPath = photoPath.replace("..\\\\webapps\\\\adssp\\\\", "").replace("\\\\", "/") + "?cT=" + System.currentTimeMillis();
                        objParams.put("PHOTO_EXIST", true);
                     } else {
                        objParams.put("PHOTO_EXIST", false);
                     }

                     String imgSrc = CommonUtil.getFQPURL(photoPath, request);
                     objParams.put("PHOTO_PATH", imgSrc);
                  }

                  ArrayList disColDets = (ArrayList)objDet.get("SEL_DIS_COLS_DET");
                  JSONObject mailMobAttributes = SecondaryAttributesHandler.getAttributeDetails(domName);
                  JSONArray mails = mailMobAttributes.getJSONArray("mail");
                  JSONArray mobiles = mailMobAttributes.getJSONArray("mobile");
                  ArrayList mailArr = new ArrayList();
                  ArrayList mobArr = new ArrayList();

                  for (int kx = 0; kx < mails.length(); kx++) {
                     JSONObject attrDetails = mails.getJSONObject(kx);
                     if ((Boolean)attrDetails.get("IS_ENABLED")) {
                        mailArr.add(((String)attrDetails.get("ATTRIBUTE_NAME")).toLowerCase());
                     }
                  }

                  for (int kxx = 0; kxx < mobiles.length(); kxx++) {
                     JSONObject attrDetails = mobiles.getJSONObject(kxx);
                     if ((Boolean)attrDetails.get("IS_ENABLED")) {
                        mobArr.add(((String)attrDetails.get("ATTRIBUTE_NAME")).toLowerCase());
                     }
                  }

                  for (int cInd = 0; cInd < disColDets.size(); cInd++) {
                     JSONObject attributeDetails = new JSONObject();
                     JSONArray multiAttrDetails = new JSONArray();
                     Properties prop = (Properties)disColDets.get(cInd);
                     String disName = prop.getProperty("ATTRIB_DISP_NAME");
                     Integer attId = (Integer)prop.get("ATTRIB_ID");
                     String val = hash.get(disName) != null ? rb.getString((String)hash.get(disName)) : "";
                     int sortOrder = hash.get(disName + "_order") != null ? (Integer)hash.get(disName + "_order") : -1;
                     String ldapName = prop.getProperty("ATTRIB_LDAP_NAME");
                     if (attId.equals(2011) || attId.equals(2012) || attId.equals(2031) || attId.equals(10011) || attId.equals(10060) || attId.equals(10061)) {
                        attributeDetails.put("multiValues", true);
                        Hashtable multiValues = (Hashtable)multipleValuesSids.get(objGUID);
                        ArrayList values = (ArrayList)multiValues.get(attId);

                        for (int v = 0; v < values.size(); v++) {
                           if (v != 0) {
                              val = val + ",";
                           } else {
                              val = "";
                           }

                           val = val + (String)values.get(v);
                           multiAttrDetails.put(v, (String)values.get(v));
                        }

                        attributeDetails.put("multiAttrValues", multiAttrDetails);
                     }

                     if (mailArr.contains(ldapName.toLowerCase()) && !val.equals("-") && StrUtil.isValidEmailID(val) && userMail.equals("-")) {
                        userMail = val;
                     }

                     if (mobArr.contains(ldapName.toLowerCase()) && !val.equals("-") && StrUtil.isValidMobileNo(val) && userMobile.equals("-")) {
                        userMobile = val;
                     }

                     String disVal = val.length() > 25 ? val.substring(0, 25) + "\u202a...\u202c" : val;
                     if (cInd <= 4) {
                        attributeDetails.put("attDispName", rb.getString(disName));
                        attributeDetails.put("attMoreData", disVal);
                        attributeDetails.put("attValue", val);
                        if (sortOrder != -1) {
                           attributeDetails.put("sortIndex", sortOrder);
                        }

                        if (j == 0) {
                           title.put(cInd, rb.getString(disName));
                        }

                        if (!val.equals("-") && StrUtil.isValidMobileNo(val)) {
                           attributeDetails.put("isMobile", "true");
                        } else if (!val.equals("-") && StrUtil.isValidEmailID(val)) {
                           attributeDetails.put("isMail", "true");
                        }
                     } else {
                        attributeDetails.put("more", true);
                        attributeDetails.put("attDispName", rb.getString(disName));
                        attributeDetails.put("attMoreData", disVal);
                        attributeDetails.put("attValue", val);
                        if (sortOrder != -1) {
                           attributeDetails.put("sortIndex", sortOrder);
                        }

                        if (!val.equals("-") && StrUtil.isValidMobileNo(val)) {
                           attributeDetails.put("isMobile", "true");
                        } else if (!val.equals("-") && StrUtil.isValidEmailID(val)) {
                           attributeDetails.put("isMail", "true");
                        }
                     }

                     objDisplayDetails.put(cInd, attributeDetails);
                  }

                  objParams.put("ID", obj + "_" + j);
                  objParams.put("OBJECT_DETAILS", objDisplayDetails);
                  objParams.put("MAIL", userMail);
                  objParams.put("MOBILE", userMobile);
                  employeeDisplayDetails.put(j, objParams);
               }

               searchResultDetails.put("displayDetails", employeeDisplayDetails);
               searchResultDetails.put("title", title);
               searchResultDetails.put("objectType", obj);
               if (objRes.size() != 0) {
                  break;
               }
            }
         }
      } catch (Exception var57) {
         var57.printStackTrace();
      }

      return searchResultDetails;
   }
}
