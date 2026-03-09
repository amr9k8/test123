package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.webclient.reports.ReportBean;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

public class ADSSPReportUtil {
   public static void fillDomainDetails(HttpServletRequest request, ReportBean bean, Hashtable domainDetails) {
      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         String domainName = request.getParameter("domainName");
         if (domainName == null
            && bean.get("reportId").equals(bean.get("previousReportId"))
            && bean.get("domainName") != null
            && !bean.getString("domainName").equals("")) {
            domainName = bean.getString("domainName");
         }

         ArrayList domainList = (ArrayList)bean.get("domainList");
         if (domainList == null || domainList.size() == 0) {
            bean.set("domains", new String[0]);
            Hashtable domains = DomainHandler.getDomainsAndOUs(loginId);
            bean.set("dnDomainNameMap", domains.get("dnDomainNameMap"));
            bean.set("domainList", domains.get("domainList"));
         }

         String[] domainArray = request.getParameterValues("domains");
         if (!ADMPRoleHandler.isADSSPUser(loginId)) {
            domainName = DomainHandler.getDomainName(loginId);
         }

         Hashtable domainOUList = (Hashtable)bean.get("domainOUList");
         Hashtable dnDomainNameMap = (Hashtable)bean.get("dnDomainNameMap");
         getDomain(domainName, domainArray, domainOUList, dnDomainNameMap, domainDetails);
         bean.set("domainName", (String)domainDetails.get("DOMAIN_NAME"));
         TechnicianUtil.setReportOUMapping(bean, loginId, (String)bean.get("domainName"));
         domainOUList = (Hashtable)bean.get("domainOUList");
         String domainDN = DomainUtil.getDomainData((String)bean.get("domainName"), "DEFAULT_NAMING_CONTEXT");
         if (domainOUList.get(domainDN) != null) {
            domainDetails.put("OU_LIST", (ArrayList)domainOUList.get(domainDN));
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static void getDomain(String domainName, String[] domainArray, Hashtable domainOUList, Hashtable dnDomainNameMap, Hashtable domainDetails) {
      ArrayList ouList = null;

      try {
         if (domainArray != null) {
            for (String domain : domainArray) {
               if (!domainOUList.isEmpty()) {
                  ouList = (ArrayList)domainOUList.get(domain);
               }

               domainName = (String)dnDomainNameMap.get(domain);
            }
         }

         if (domainName == null) {
            Hashtable hash = DomainHandler.getConfiguredDomains();
            Enumeration e = hash.keys();

            while (e.hasMoreElements()) {
               String distinguishedName = (String)e.nextElement();
               Properties p = (Properties)hash.get(distinguishedName);
               String defaultDomain = (String)p.get("IS_DEFAULT_DOMAIN");
               if (defaultDomain.equalsIgnoreCase("true")) {
                  domainName = (String)p.get("DOMAIN_NAME");
                  break;
               }
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      if (ouList == null) {
         ouList = new ArrayList();
      }

      domainDetails.put("OU_LIST", ouList);
      domainDetails.put("DOMAIN_NAME", domainName);
   }
}
