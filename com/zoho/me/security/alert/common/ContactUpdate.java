package com.zoho.me.security.alert.common;

import com.zoho.me.security.alert.bean.SecurityAlertDataHandler;
import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ContactUpdate extends HttpServlet {
   private static final long serialVersionUID = 1L;
   private static final String CONTACT = "/cntupt";
   private static final String UNSUB = "/unsub";
   private static final String PRIMARY = "/makeprimary";

   public void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
      String path = request.getServletPath();
      switch (path) {
         case "/cntupt":
            this.contactUpdate(request, response);
            break;
         case "/unsub":
            this.unsubscribe(request, response);
            break;
         case "/makeprimary":
            try {
               this.makePrimary(request, response);
            } catch (Exception var7) {
               var7.printStackTrace();
            }
      }
   }

   public void makePrimary(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String newPrimary = request.getParameter("email").trim();
      SecurityAlertContact sec = new SecurityAlertContact();
      String resp = sec.changePrimaryEmail(newPrimary);
      response.getWriter().write(resp);
   }

   public void unsubscribe(HttpServletRequest request, HttpServletResponse response) throws IOException {
      SecurityAlertContact sec = new SecurityAlertContact();
      String resp = sec.unSubscribe(request.getParameter("email").trim(), request.getParameter("type").trim());
      response.getWriter().write(resp);
   }

   public void contactUpdate(HttpServletRequest request, HttpServletResponse response) throws IOException {
      String msg = "error";

      try {
         SecurityAlertDataHandler sadh = null;

         try {
            sadh = (SecurityAlertDataHandler)Class.forName(Config.getInstance().getDataHandler()).newInstance();
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var8) {
            var8.printStackTrace();
         }

         if (sadh.allowUserToUpdate(request)) {
            AlertCommonData acd = sadh.getCommanData();
            acd.setPrimaryContact(request.getParameter("Primary_contact_email").trim());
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

            if (request.getParameter("cc") != null) {
               acd.setCcs(request.getParameter("cc"));
            }

            SecurityAlertContact scu = new SecurityAlertContact();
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
