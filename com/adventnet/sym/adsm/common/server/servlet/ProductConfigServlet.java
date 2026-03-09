package com.adventnet.sym.adsm.common.server.servlet;

import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.sym.adsm.common.server.admin.AdminHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADSSPProductAuthenticator;
import com.manageengine.ads.fw.authentication.ADSProductAuthenticator;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class ProductConfigServlet extends HttpServlet {
   public static final String ME_SERVICEDESK_PLUS = "ManageEngine ServiceDesk Plus";
   private static Logger logger = Logger.getLogger(ProductConfigServlet.class.getName());

   public void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         String productName = StringUtil.XSSEscape(request.getParameter("product"));
         String message = "Unable to integrate with "
            + productName
            + ". Please upgrade "
            + productName
            + " and try again. Do keep us(support@adselfserviceplus.com) posted if you still see the error message.";
         if (productName != null && productName.equals("ManageEngine ServiceDesk Plus")) {
            String appName = request.getParameter("appName");
            if (appName != null && appName.equals(CommonUtil.getProductName())) {
               message = addProductDetails(request, productName, message);
            }
         }

         PrintWriter out = response.getWriter();
         response.setContentType("text/html");
         out.println(IAMEncoder.encodeHTML(message));
         out.close();
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   private static String addProductDetails(HttpServletRequest request, String productName, String message) {
      try {
         String adminName = request.getParameter("USERNAME");
         String adminPassword = request.getParameter("PASSWORD");
         if (adminName == null) {
            message = "Successfully Configured.";
         }

         ADSProductAuthenticator authenticator = new ADSSPProductAuthenticator();
         if (authenticator.isProductSuperAdmin(adminName, adminPassword)) {
            Properties productSettings = new Properties();
            String protocol = request.getParameter("protocol");
            if (!protocol.equals("http") && !protocol.equals("https")) {
               message = "Insufficient data.";
            } else {
               productSettings.put("PROTOCOL", protocol);
               productSettings.put("HOST", StringUtil.XSSEscape(com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request)));
               productSettings.put("HOST_PARAM", StringUtil.XSSEscape(request.getParameter("host")));
               productSettings.put("PORT", Integer.valueOf(request.getParameter("port")));
               if (request.getParameter("TECHNICIAN_KEY") == null) {
                  productSettings.put("TECHNICIAN_KEY", "");
               } else {
                  productSettings.put("TECHNICIAN_KEY", StringUtil.XSSEscape(request.getParameter("TECHNICIAN_KEY")));
               }

               logger.log(Level.INFO, productSettings.toString());
               AdminHandler.addProductDetails(productName, productSettings);
            }
         }

         message = "Successfully Configured.";
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return message;
   }
}
