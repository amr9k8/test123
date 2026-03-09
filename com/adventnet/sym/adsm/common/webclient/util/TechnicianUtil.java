package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.webclient.reports.ReportBean;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class TechnicianUtil {
   private static Logger logger = Logger.getLogger(TechnicianUtil.class.getName());

   public static void loadHtmlFields(HttpServletRequest req, HttpServletResponse res, String action) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(req);
      if (action.equals("changeRole")) {
         String userId = req.getParameter("userId");

         try {
            res.setContentType("text/html");
            PrintWriter out = res.getWriter();
            out.write("<table width=\"100%\" cellpadding=\"5\" cellspacing=\"2\" style=\"border:5px solid #8EA5D5; background-color:#fff\">");
            out.write("<tr>");
            out.write("<td colspan\"2\" class=\"blacktxtbold\">&nbsp;&nbsp;Change Role </td>");
            out.write("</tr>");
            out.write("<tr>");
            out.write("<td colspan=\"2\"><img src=\"images/gray_line1.gif\" width=\"100%\" height=\"1\"></span></td>");
            out.write("</tr>");
            out.write("<tr>");
            out.write("<td width=\"45%\" align=\"right\" class=\"blacktxtbold\">&nbsp;" + rb.getString("adssp.common.text.user_name") + " : </td>");
            out.write("<td class=\"blacktxt\">&nbsp;" + IAMEncoder.encodeHTML(req.getParameter("userName")) + "</td>");
            out.write("</tr>");
            out.write("<tr>");
            out.write("<td width=\"45%\" align=\"right\" class=\"blacktxtbold\">" + rb.getString("adssp.admin.configuration.tech_select_role"));
            out.write("</td><td>");
            out.write("&nbsp;&nbsp;<select id=\"changeRoleID\" name=\"changeRoleID\" class=\"combox\">");
            ArrayList admpRolesList = ADMPRoleHandler.getADMPRoles();

            for (int l = 0; l < admpRolesList.size(); l++) {
               Hashtable hash = (Hashtable)admpRolesList.get(l);
               Long roleId = (Long)hash.get("ADMP_ROLE_ID");
               String roleName = (String)hash.get("ADMP_ROLE_NAME");
               out.println("<option value=\"" + IAMEncoder.encodeHTMLAttribute(Long.toString(roleId)) + "\">" + IAMEncoder.encodeHTML(roleName));
            }

            out.println("</select>");
            out.write("</td></tr>");
            String arguments = "'" + action + "','" + userId + "'";
            out.write("<tr><td colspan=\"2\" align=\"center\">");
            out.println(
               "<input type=\"button\" name=\"Save\" value=\"Save\" onClick=\"javascript:saveChanges("
                  + IAMEncoder.encodeJavaScript(arguments)
                  + ")\" class=\"button\" >"
            );
            out.println(
               "&nbsp;&nbsp;<input type=\"button\" name=\"Cancel\" value=\"Cancel\" onClick=\"javascript:unfreezeAndClose('TechnicianDiv')\" class=\"button\" >"
            );
            out.println("</td></tr>");
            out.write("</table>");
            out.close();
         } catch (Exception var12) {
            var12.printStackTrace();
         }
      } else if (action.equals("changePassword")) {
         String userId = req.getParameter("userId");

         try {
            res.setContentType("text/html");
            PrintWriter out = res.getWriter();
            out.write("<table width=\"100%\" cellpadding=\"5\" cellspacing=\"2\" style=\"border:5px solid #8EA5D5; background-color:#fff\">");
            out.write("<tr>");
            out.write("<td colspan=\"2\" align=\"left\" class=\"blacktxtbold\">&nbsp;&nbsp;Change Password</td>");
            out.write("</tr>");
            out.write("<tr>");
            out.write("<td colspan=\"2\"><img src=\"images/gray_line1.gif\" width=\"100%\" height=\"1\"></span></td>");
            out.write("</tr>");
            out.write("<tr><td colspan=\"2\" align=\"center\">");
            out.write("<span id=\"popUpStatus\" style=\"display:none\"></span>");
            out.write("</td></tr>");
            out.write("<tr>");
            out.write("<td width=\"45%\" align=\"right\" class=\"blacktxtbold\">" + rb.getString("adssp.common.text.user_name") + "&nbsp;:&nbsp;</td>");
            out.write("<td class=\"blacktxt\">&nbsp;&nbsp;" + IAMEncoder.encodeHTML(req.getParameter("userName")) + " </td>");
            out.write("</tr>");
            out.write("<tr>");
            out.write("<td width=\"45%\" align=\"right\" class=\"blacktxtbold\">" + rb.getString("adssp.admin.configuration.tech_password") + "</td>");
            out.write("<td>&nbsp;<input type=\"password\" id=\"NEW_PWD\" name=\"NEW_PWD\" class=\"textarea\"></td>");
            out.write("</tr>");
            out.write("<tr>");
            out.write("<td width=\"45%\" align=\"right\" class=\"blacktxtbold\">" + rb.getString("adssp.admin.configuration.tech_confirm_password") + "</td>");
            out.write("<td>&nbsp;<input type=\"password\" id=\"CONFIRM_PWD\" name=\"CONFIRM_PWD\" value=\"\" class=\"textarea\"></td>");
            out.write("</tr>");
            String arguments = "'" + action + "','" + userId + "'";
            logger.log(Level.INFO, "argument .... : " + arguments);
            out.write("<tr><td wdith=\"30%\" align=\"center\" colspan=\"2\">");
            out.println(
               "<input type=\"button\" name=\"Save\" value=\"Save\" onClick=\"javascript:saveChanges("
                  + IAMEncoder.encodeHTML(arguments)
                  + ")\" class=\"button\" >"
            );
            out.println(
               "&nbsp;&nbsp;<input type=\"button\" name=\"Cancel\" value=\"Cancel\" onClick=\"javascript:unfreezeAndClose('TechnicianDiv')\" class=\"button\" >"
            );
            out.write("</td></tr></table>");
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }
   }

   public static void setReportOUMapping(ReportBean bean, Long loginId, String domainName) {
      setReportOUMapping(bean, loginId, domainName, null);
   }

   public static void setReportOUMapping(ReportBean bean, Long loginId, String domainName, String domainDN) {
      try {
         if (domainName == null) {
            domainName = (String)bean.get("domainName");
         }

         ArrayList techOuList = ReportHandler.getUserVsReportOUMapping(loginId, (Integer)bean.get("reportId"), domainName);
         Hashtable domainOUList = (Hashtable)bean.get("domainOUList");
         if (techOuList != null && techOuList.size() > 0) {
            if (domainDN == null) {
               domainDN = DomainUtil.getDomainData((String)bean.get("domainName"), "DEFAULT_NAMING_CONTEXT");
            }

            domainOUList.put(domainDN, techOuList);
            bean.set("domainOUList", domainOUList);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }
}
