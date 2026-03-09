package com.manageengine.ads.fw.license;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.iamapps.util.CountryUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdateUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.Charset;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.mime.HttpMultipartMode;
import org.apache.http.entity.mime.MultipartEntity;
import org.apache.http.entity.mime.content.StringBody;
import org.apache.http.impl.client.DefaultHttpClient;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONObject;

public class PartnerDetailsAction extends DispatchAction {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public String getPartnerDetails(String country) {
      String result = "";

      try {
         String url = CommonUtil.getProductParamValue("VIEW_LEAD_RESELLER_URL");
         result = RoboUpdateUtil.processCreatorURL(url + "&raw=true&criteria=(Country==" + country + ")");
         result = StrUtil.decodeURIComponent(result);
      } catch (Exception var4) {
         result = "Error";
         logger.log(Level.SEVERE, "Exception in Viewing record:" + var4.toString());
      }

      return result;
   }

   public ActionForward addLeadDetails(ActionMapping mapping, ActionForm fout, HttpServletRequest request, HttpServletResponse response) {
      try {
         String name = request.getParameter("Name");
         String email = request.getParameter("Email");
         String country = request.getParameter("Country");
         String baseBuildLanguage = request.getParameter("baseBuildLanguage");
         String operation = request.getParameter("operation");
         String forwardPage = request.getParameter("forwardPage");
         JSONArray arr1 = new JSONArray();
         JSONObject countryValues = CountryUtil.getCountryDetails("CO", country);
         if (countryValues == null) {
            logger.log(Level.SEVERE, "The given country value is not supported");
            return null;
         } else {
            if (operation.equalsIgnoreCase("add")) {
               PartnerDetailsAction.AddLeadDetails action = new PartnerDetailsAction.AddLeadDetails(name, email, country, baseBuildLanguage);
               action.start();
            } else {
               country = CommonUtil.getProductParamValue("CURRENT_COUNTRY");
               if (country == null || country.isEmpty()) {
                  return null;
               }
            }

            String res = this.getPartnerDetails(country);
            String errorMsg = "";
            if (res.equals("Error")) {
               errorMsg = "Connectiviy Error";
            } else {
               JSONObject obj1 = new JSONObject(res);
               arr1 = obj1.getJSONArray("Resellers_Details");
            }

            request.setAttribute("Resellers_Details", arr1);
            request.setAttribute("Country", country);
            request.setAttribute("errorMsg", errorMsg);
            return mapping.findForward(forwardPage);
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception in adding record: " + var16.toString());
         return null;
      }
   }

   public void getResellerDetails(JSONArray resellerDetails) {
      try {
         for (int i = 0; i < resellerDetails.length(); i++) {
            JSONObject reseller = (JSONObject)resellerDetails.get(i);
            JSONArray addrArray = new JSONArray();
            String address = reseller.optString("Address", null);
            String[] lines = address.split("\\r\\n|\\n|\\r");

            for (int j = 0; j < lines.length; j++) {
               addrArray.put(lines[j]);
            }

            reseller.put("Address", addrArray);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public ActionForward getLeadDetails(ActionMapping mapping, ActionForm fout, HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject responseObj = new JSONObject();
         String name = request.getParameter("Name");
         String email = request.getParameter("Email");
         String country = request.getParameter("Country");
         String baseBuildLanguage = request.getParameter("baseBuildLanguage");
         String operation = request.getParameter("operation");
         JSONArray resellerDetailsArray = new JSONArray();
         JSONObject countryValues = CountryUtil.getCountryDetails("CO", country);
         if (countryValues == null) {
            logger.log(Level.SEVERE, "The given country value is not supported");
            return null;
         }

         if (operation.equalsIgnoreCase("add")) {
            PartnerDetailsAction.AddLeadDetails action = new PartnerDetailsAction.AddLeadDetails(name, email, country, baseBuildLanguage);
            action.start();
         } else {
            country = CommonUtil.getProductParamValue("CURRENT_COUNTRY");
            if (country == null || country.isEmpty()) {
               CommonUtil.setResponseJSON(response, responseObj.toString());
               return null;
            }
         }

         String res = this.getPartnerDetails(country);
         String errorMsg = "";
         if (res.equals("Error")) {
            errorMsg = "Connectiviy Error";
         } else {
            JSONObject resellerObj = new JSONObject(res);
            resellerDetailsArray = resellerObj.getJSONArray("Resellers_Details");
            this.getResellerDetails(resellerDetailsArray);
         }

         responseObj.put("Resellers_Details", resellerDetailsArray);
         responseObj.put("Country", country);
         responseObj.put("errorMsg", errorMsg);
         CommonUtil.setResponseJSON(response, responseObj.toString());
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception in adding record: " + var16.toString());
      }

      return null;
   }

   class AddLeadDetails extends Thread {
      String name = "";
      String email = "";
      String country = "";
      String baseBuildLanguage = "";

      public AddLeadDetails(String name, String email, String country, String baseBuildLanguage) {
         this.name = name;
         this.email = email;
         this.country = country;
         this.baseBuildLanguage = baseBuildLanguage;
      }

      @Override
      public void run() {
         try {
            ADSResourceBundle rb = I18N.getInstance().getBundle(Locale.getDefault());
            JSONObject licenseDetails = LicenseManager.getLicenseDetails();
            String toAddress = licenseDetails.optString("LICENSE_MAIL_ID", "");
            String LicenseType = rb.getString(licenseDetails.optString("LICENSE_TYPE", null));
            String buildNo = licenseDetails.optString("BUILD_NO", null);
            String productId = String.valueOf(CommonUtil.getProductId());
            CommonUtil.setProductParamValue(productId, "CURRENT_COUNTRY", this.country);
            String url = CommonUtil.getProductParamValue("ADD_LEAD_RESELLER_URL");
            String text = "<ZohoCreator><applicationlist><application name='leads-from-resellers'><formlist><form name='Leads_Details'>";
            text = text
               + "<add><field name='Name'><value>"
               + this.name
               + "</value></field><field name='Email'><value>"
               + this.email
               + "</value></field><field name='Phone'><value></value></field><field name='Country'><value>"
               + this.country
               + "</value></field><field name='Build_Number'><value>"
               + buildNo
               + "</value></field><field name='BuildLanguage'><value>"
               + this.baseBuildLanguage
               + "</value></field><field name='LicenseType'><value>"
               + LicenseType
               + "</value></field><field name='LicenseEmail'><value>"
               + toAddress
               + "</value></field></add>";
            text = text + "</form></formlist></application></applicationlist></ZohoCreator>";
            MultipartEntity entity = new MultipartEntity(HttpMultipartMode.BROWSER_COMPATIBLE);
            entity.addPart("XMLString", StringBody.create(text, "text/plain", Charset.forName("UTF-8")));
            HttpPost docsPost = new HttpPost();
            docsPost.setEntity(entity);
            URI uriObject = new URI(url);
            docsPost.setURI(uriObject);
            DefaultHttpClient httpClient = new DefaultHttpClient();
            PartnerDetailsAction.logger.log(Level.INFO, "after httpclient");
            HttpResponse httpResponse = httpClient.execute(docsPost);
            PartnerDetailsAction.logger.log(Level.INFO, "after execute");
            InputStream is = httpResponse.getEntity().getContent();
            BufferedReader br = new BufferedReader(new InputStreamReader(is));
            String result = br.readLine();
            PartnerDetailsAction.logger.log(Level.INFO, "  Result:  " + result);
            if (result.contains("Success")) {
               PartnerDetailsAction.logger.log(Level.INFO, "Success After Adding entry in Lead details");
            } else {
               PartnerDetailsAction.logger.log(Level.INFO, "Failed After Adding entry in Lead details");
            }
         } catch (Exception var17) {
            PartnerDetailsAction.logger.log(Level.SEVERE, "Exception in adding record: " + var17.toString());
         }
      }
   }
}
