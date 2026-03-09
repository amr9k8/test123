package com.zoho.me.security.alert.common;

import com.zoho.me.security.alert.bean.ECSecurityAlertDataHandler;
import com.zoho.me.security.alert.common.ec.AlertCommonECData;
import com.zoho.me.security.alert.common.ec.ECSecurityAlertContact;
import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ECContactUpdate extends HttpServlet {
   private static final long serialVersionUID = 1L;
   private static final String UNSUB = "/ecunsub";
   public static final String ECCONTACT = "/eccntupt";

   public void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
      request.setCharacterEncoding("UTF-8");
      String path = request.getServletPath();
      switch (path) {
         case "/eccntupt":
            this.contactUpdate(request, response);
            break;
         case "/ecunsub":
            this.unsubscribe(request, response);
      }
   }

   private void unsubscribe(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ECSecurityAlertContact sec = new ECSecurityAlertContact();
      JSONObject resp = sec.unSubscribe(request.getParameter("email"), request.getParameter("type"));
      response.getWriter().write(resp.toString());
   }

   private void contactUpdate(HttpServletRequest request, HttpServletResponse response) throws IOException {
      String msg = "error";

      try {
         ECSecurityAlertDataHandler sadh = null;

         try {
            sadh = (ECSecurityAlertDataHandler)Class.forName(Config.getInstance().getDataHandler()).newInstance();
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var8) {
            var8.printStackTrace();
         }

         if (sadh.allowUserToUpdate(request)) {
            AlertCommonECData acd = sadh.getCommanData();
            acd.setContacts(request.getParameter("contacts"));
            if (request.getParameter("Telephone_number") != null) {
               acd.setTelephone(request.getParameter("Telephone_number").trim());
            } else {
               acd.setTelephone("");
            }

            acd.setCountry(request.getParameter("Country").trim());
            acd.setOrgName(request.getParameter("Organization_name").trim());
            if (request.getParameter("State") != null) {
               acd.setState(request.getParameter("State").trim());
            }

            ECSecurityAlertContact scu = new ECSecurityAlertContact();
            scu.init(false);
            JSONObject res = scu.uploadContactInfo(acd);
            msg = res.getString("msg");
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      response.getWriter().write(msg);
   }
}
