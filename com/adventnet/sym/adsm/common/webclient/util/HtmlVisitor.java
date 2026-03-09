package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.sym.adsm.common.server.admin.SearchProfileHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.StringTokenizer;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.htmlparser.Attribute;
import org.htmlparser.Parser;
import org.htmlparser.Tag;
import org.htmlparser.tags.Div;
import org.htmlparser.util.NodeList;
import org.htmlparser.visitors.NodeVisitor;

public class HtmlVisitor extends NodeVisitor {
   private String type = null;
   private String logonMsg = "";
   private String hideLogonForm = "";
   private static Logger logger = Logger.getLogger(HtmlVisitor.class.getName());

   public HtmlVisitor(String type, String logonMsg, String hideLogonForm) {
      this.type = type;
      this.logonMsg = logonMsg;
      this.hideLogonForm = hideLogonForm;
   }

   private void removeInnerHtml(Tag tag) {
      try {
         if (tag instanceof Div) {
            int cc = ((Div)tag).getChildCount();
            if (cc != -1) {
               for (int i = cc; i > 0; i--) {
                  try {
                     ((Div)tag).removeChild(0);
                  } catch (Exception var5) {
                     var5.printStackTrace();
                  }
               }
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   private void updateOChart(Tag tag, String... args) {
      try {
         Parser pr = null;
         String styleVal = args[1];
         if (styleVal.contains("all-scroll") && !"load".equalsIgnoreCase(args[0])) {
            styleVal = styleVal.replace("all-scroll", "pointer");
         }

         StringBuilder childDiv = new StringBuilder();
         Hashtable spDetails = SearchProfileHandler.getInstance().getSearchProfileDetails(1L);
         Long isSPEnOnLogonPage = new Long((String)spDetails.get("SHOW_ON_LOGIN_PAGE"));
         if (isSPEnOnLogonPage != null && isSPEnOnLogonPage.equals(1L) && !"save".equalsIgnoreCase(args[0])) {
            childDiv.append("<div class=\"flLeft\">");
            childDiv.append(
               "<a link=\"OrganizationChart.cc?methodToCall=show&selectedTab=dash\" href=\"#\" style=\"cursor:all-scroll;\" class=\"fntFamily fntSize\">${adssp.admin.customize.logon.drag_drop_org_chart}</a>"
            );
            childDiv.append("</div>");
            childDiv.append("<div id=\"oChart_Opt\" class=\"flLeft\" style=\"margin:0 0 0 7px;\"></div>");
         }

         tag.setAttribute("style", styleVal.toString());
         pr = Parser.createParser(childDiv.toString(), System.getProperty("file.encoding"));
         NodeList nList = pr.parse(null);
         tag.setChildren(nList);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   private void updateESeach(Tag tag, String... args) {
      try {
         String styleVal = args[1];
         Parser pr = null;
         StringBuilder childDiv = new StringBuilder();
         if (styleVal.contains("all-scroll") && !"load".equalsIgnoreCase(args[0])) {
            styleVal = styleVal.replace("all-scroll", "pointer");
         }

         if ("save".equalsIgnoreCase(args[0])) {
            this.removeInnerHtml(tag);
         } else {
            Hashtable spDetails = SearchProfileHandler.getInstance().getSearchProfileDetails(1L);
            String showOnLoginPage = (String)spDetails.get("SHOW_ON_LOGIN_PAGE");
            String isESearchEnabled = (String)spDetails.get("IS_ENABLED");
            Boolean isEmpSearchEnabled = "1".equals(showOnLoginPage) && "1".equals(isESearchEnabled);
            if (isEmpSearchEnabled) {
               childDiv.append("<div class=\"flLeft\">");
               childDiv.append("<div class=\"flLeft searchBoxLeft\"></div>");
               childDiv.append("<div class=\"flLeft searchBoxCenter\" style=\"overflow:hidden;\">");
               childDiv.append("<div class=\"flLeft searchBoxArrow\"></div>");
               childDiv.append(
                  "<div class=\"flLeft\"><input type=\"text\" id=\"searchString\" name=\"searchString\" readonly=\"true\" class=\"textfield fntSize fntfamily normalFont\" style=\"border:none; width:156px; height:22px;\" valign=\"top\" value=\"${adssp.login.esearch.emp_search.text}\" /></div>"
               );
               childDiv.append("</div>");
               childDiv.append("<div class=\"flLeft common-bgcolor searchBoxRightBg\"><div class=\"flLeft searchBoxRight\"></div></div>");
               childDiv.append("<div class=\"clearAll\"></div>");
               childDiv.append("</div>");
               childDiv.append("<div id=\"Esearch_Opt\" align=\"right\" class=\"flLeft\" style=\"margin:3px 0 0 5px;\" ></div>");
               if (!styleVal.toLowerCase().contains("width")) {
                  styleVal = styleVal + ";width:260px;";
               }
            }
         }

         tag.setAttribute("style", styleVal.toString());
         pr = Parser.createParser(childDiv.toString(), System.getProperty("file.encoding"));
         NodeList nList = pr.parse(null);
         tag.setChildren(nList);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   private void updateLoginFrame(Tag tag, String... args) {
      try {
         if ("load".equalsIgnoreCase(args[0]) || "save".equalsIgnoreCase(args[0])) {
            this.removeInnerHtml(tag);
         }

         String styleVal = args[1];
         if (styleVal.contains("all-scroll")) {
            styleVal = styleVal.replace("all-scroll", "pointer");
         }

         logger.log(Level.INFO, "Before Update Style :" + styleVal + "::TYPE::" + args[0]);
         Parser pr = null;
         StringBuilder childDiv = new StringBuilder();
         if ("save".equalsIgnoreCase(args[0])) {
            StringTokenizer st = new StringTokenizer(styleVal, ";");
            StringBuilder sb = new StringBuilder();

            while (st.hasMoreTokens()) {
               String css = st.nextToken().toLowerCase();
               if (!css.trim().startsWith("border")
                  && !css.trim().startsWith("opacity")
                  && !css.trim().startsWith("filter")
                  && !css.trim().startsWith("background")
                  && !css.trim().startsWith("z-index")) {
                  if (!css.trim().startsWith("display") && !css.trim().startsWith("visibility")) {
                     sb.append(css);
                  } else {
                     String val = this.getFormDisplayStatus(this.hideLogonForm);
                     sb.append(val);
                  }

                  sb.append(";");
               }
            }

            styleVal = sb.toString();
            childDiv.append("<div id=\"LoginFrame_txt\" style=\"display: none;clear:both;\" align=\"center\"></div>");
            childDiv.append(
               "<iframe id=\"domainLogin\" name=\"domainLogin\" height=\"285\" width=\"100%\" marginheight=\"0\" marginwidth=\"0\" frameborder=\"0\" scrolling=\"auto\" src=\"images/admin-bg-center.gif\" style=\"position:absolute; z-index:0;\" application=\"yes\"></iframe>"
            );
         } else if ("load".equalsIgnoreCase(args[0])) {
            styleVal = styleVal + "visibility:visible; background:white; ";
            if ("true".equalsIgnoreCase(this.hideLogonForm)) {
               styleVal = styleVal + "FILTER: alpha(opacity=60);opacity:0.4;";
            }

            childDiv.append("<table border=\"0\" cellspacing=\"0\" cellpadding=\"0\">");
            childDiv.append("<tr>");
            childDiv.append("<td width=\"5\" height=\"5\" class=\"darkCurveTopLeft\"></td>");
            childDiv.append("<td class=\"darkCurveTopCenter\"></td>");
            childDiv.append("<td width=\"5\" height=\"5\" class=\"darkCurveTopRight\"></td>");
            childDiv.append("</tr>");
            childDiv.append("<tr>");
            childDiv.append("<td class=\"darkLeftBdr\">&nbsp;</td>");
            childDiv.append("<td>");
            childDiv.append("<div id=\"LoginFrame_Opt\" name=\"LoginFrame_Opt\" style=\"float:right; height:15px; \">&nbsp;</div>");
            childDiv.append("<table id=\"LoginTable\" align=\"center\" border=\"0\" cellpadding=\"3\" cellspacing=\"3\" class=\"fntSize fntFamily\">");
            childDiv.append("<tbody>");
            childDiv.append(
               "<tr><td colspan=\"2\" class=\"signinBorder normalBoldFont fontSize12 fntFamily common-textcolor\"><div style=\"float:left;\">${adssp.login.esearch.header.sign_in}</div></td></tr>"
            );
            childDiv.append(
               "<tr><td style=\"white-space:nowrap;\" class=\"normalBoldFont\">${adssp.common.text.user_name}&nbsp;:&nbsp;</td><td><input type=\"text\" id=\"j_username\" readonly=\"true\" class=\"textfield fntSize fntFamily\"></td></tr>"
            );
            childDiv.append(
               "<tr><td style=\"white-space:nowrap;\" class=\"normalBoldFont\">${adssp.common.text.password}&nbsp;:&nbsp;</td><td><input type=\"text\" id=\"j_password\" readonly=\"true\" class=\"textfield fntSize fntFamily\"></td></tr>"
            );
            String showDomainBox = ADSSPPersUtil.getSyMParameter("showDomainBox");
            if ("true".equalsIgnoreCase(showDomainBox)) {
               childDiv.append(
                  "<tr><td style=\"white-space:nowrap;\" class=\"normalBoldFont\">${adssp.login.admin_page.domain_user_login.text_log_on}&nbsp;:&nbsp;</td><td><select id=\"domainNameDrop\" name=\"domainName\" readonly=\"true\" class=\"comboBox fntSize fntFamily\" style=\"width:205px\"></select></td></tr>"
               );
            }

            childDiv.append(
               "<tr><td>&nbsp;</td><td align=\"center\">&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;<div class=\"flLeft common-bgcolor common-bordercolor EnableBtn\"><input type=\"button\" class=\"normalBoldFont fntFamily fntSize\" value=\"${adssp.common.button.login}\" disabled=\"true\"></div></td></tr>"
            );
            childDiv.append("</tbody>");
            childDiv.append("</table>");
            childDiv.append("</td>");
            childDiv.append("<td class=\"darkRightBdr\">&nbsp;</td>");
            childDiv.append("</tr>");
            childDiv.append("<tr>");
            childDiv.append("<tr>");
            childDiv.append("<td height=\"5\" width=\"5\" class=\"darkCurveBottomLeft\"></td>");
            childDiv.append("<td class=\"darkCurveBottomCenter\">  </td>");
            childDiv.append("<td height=\"5\" width=\"5\" class=\"darkCurveBottomRight\"></td>");
            childDiv.append("</tr>");
            childDiv.append("</table>");
         } else {
            StringTokenizer st = new StringTokenizer(styleVal, ";");
            StringBuilder sb = new StringBuilder();

            while (st.hasMoreTokens()) {
               String css = st.nextToken().toLowerCase();
               if (!css.trim().startsWith("display") && !css.trim().startsWith("visibility")) {
                  if (css.trim().startsWith("opacity") || css.trim().startsWith("filter")) {
                     continue;
                  }

                  sb.append(css);
               } else {
                  String val = this.getFormDisplayStatus(this.hideLogonForm);
                  sb.append(val);
               }

               sb.append(";");
            }

            styleVal = sb.toString();
            childDiv.append("<div id=\"LoginFrame_txt\" style=\"display: none;clear:both;\" class=\"blacktxt\" align=\"center\"></div>");
            childDiv.append(tag.getChildren().toHtml());
         }

         logger.log(Level.INFO, "After Update Style :" + styleVal);
         pr = Parser.createParser(childDiv.toString(), System.getProperty("file.encoding"));
         NodeList nList = pr.parse(null);
         tag.setChildren(nList);
         tag.setAttribute("style", styleVal);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   private String getFormDisplayStatus(String hideLogonForm) {
      String styleVal = "";
      if ("true".equalsIgnoreCase(hideLogonForm)) {
         styleVal = "visibility:hidden;";
      } else {
         styleVal = "visibility:visible;";
      }

      return styleVal;
   }

   public void visitTag(Tag tag) {
      String elemId = tag.getAttribute("id");
      String styleVal = tag.getAttribute("style");
      String onMouseOver = tag.getAttribute("onmouseover");
      String onMouseOut = tag.getAttribute("onmouseout");
      String classAttr = tag.getAttribute("class");
      String tagName = tag.getTagName();
      Vector attrList = tag.getAttributesEx();
      Enumeration e = attrList.elements();

      while (e.hasMoreElements()) {
         String attr = ((Attribute)e.nextElement()).getName();
         if (attr != null && ("unselectable".equalsIgnoreCase(attr) || attr.indexOf("jQuery") != -1)) {
            tag.removeAttribute(attr);
         }
      }

      if ("LoginFrame".equalsIgnoreCase(elemId)) {
         this.updateLoginFrame(tag, this.type, styleVal);
      } else if ("Esearch".equalsIgnoreCase(elemId)) {
         this.updateESeach(tag, this.type, styleVal);
      } else if ("oChart".equalsIgnoreCase(elemId)) {
         this.updateOChart(tag, this.type, styleVal);
      } else if ("load".equalsIgnoreCase(this.type)) {
         if ("layoutFields".equalsIgnoreCase(elemId)) {
            if (styleVal == null) {
               styleVal = "";
            }

            styleVal = styleVal + "overflow:auto;width:100%;";
            tag.setAttribute("style", styleVal);
         }

         if ("Enrollment".equalsIgnoreCase(elemId)
            || "ChangePwd".equalsIgnoreCase(elemId)
            || "SelfUpdate".equalsIgnoreCase(elemId)
            || "hrefReset".equalsIgnoreCase(elemId)
            || "hrefUnlock".equalsIgnoreCase(elemId)) {
            tag.removeAttribute("onclick");
         }

         if ("A".equalsIgnoreCase(tagName) && !"hrefReset".equalsIgnoreCase(elemId) && !"hrefUnlock".equalsIgnoreCase(elemId)) {
            String hyperLink = tag.getAttribute("href");
            tag.setAttribute("href", "#");
            tag.setAttribute("link", hyperLink);
         }
      } else {
         if ("layoutFields".equalsIgnoreCase(elemId)) {
            styleVal = styleVal.replace("width", "980px");
            tag.setAttribute("style", styleVal);
         }

         if ("Enrollment".equalsIgnoreCase(elemId) || "ChangePwd".equalsIgnoreCase(elemId) || "SelfUpdate".equalsIgnoreCase(elemId)) {
            tag.setAttribute("onclick", "javascript:showLogonTo('" + elemId + "', '" + this.logonMsg + "')");
         } else if ("hrefReset".equalsIgnoreCase(elemId) && "save".equalsIgnoreCase(this.type)) {
            tag.setAttribute("onclick", "javascript:document.resetForm.submit()");
         } else if ("hrefUnlock".equalsIgnoreCase(elemId) && "save".equalsIgnoreCase(this.type)) {
            tag.setAttribute("onclick", "javascript:document.unLockForm.submit()");
         }

         if (styleVal != null && styleVal.contains("all-scroll")) {
            if (!"Enrollment".equalsIgnoreCase(elemId)
               && !"ChangePwd".equalsIgnoreCase(elemId)
               && !"SelfUpdate".equalsIgnoreCase(elemId)
               && !"Reset".equalsIgnoreCase(elemId)
               && !"Unlock".equalsIgnoreCase(elemId)
               && !"Reset_Image".equalsIgnoreCase(elemId)
               && !"Unlock_Image".equalsIgnoreCase(elemId)
               && !"A".equalsIgnoreCase(tagName)) {
               styleVal = styleVal.replace("all-scroll", "default");
            } else {
               styleVal = styleVal.replace("all-scroll", "pointer");
            }

            tag.setAttribute("style", styleVal);
         }

         if ("A".equalsIgnoreCase(tagName)
            && !"hrefReset".equalsIgnoreCase(elemId)
            && !"hrefUnlock".equalsIgnoreCase(elemId)
            && "Save".equalsIgnoreCase(this.type)) {
            String hyperLink = tag.getAttribute("link");
            tag.setAttribute("href", hyperLink);
         }

         if (classAttr != null && classAttr.indexOf("ui-resizable-handle") != -1) {
            tag.removeAttribute("class");
         }
      }

      if (onMouseOver != null) {
         tag.removeAttribute("onmouseover");
      }

      if (onMouseOut != null) {
         tag.removeAttribute("onmouseout");
      }

      if (classAttr != null && classAttr.contains("dashedLineMOver")) {
         classAttr = classAttr.replace("dashedLineMOver", "dashedLineMOut");
         tag.setAttribute("class", classAttr);
      }
   }
}
