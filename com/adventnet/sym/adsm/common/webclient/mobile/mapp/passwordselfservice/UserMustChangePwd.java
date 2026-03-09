package com.adventnet.sym.adsm.common.webclient.mobile.mapp.passwordselfservice;

import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordConstants;
import com.adventnet.sym.adsm.common.webclient.selfservice.implementation.UserMustChangePwdImpl;
import com.manageengine.adssp.server.configuration.layout.SULayoutHandler;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.selfservice.layout.SelfUpdateHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class UserMustChangePwd extends DispatchAction implements ChangePasswordConstants {
   private static Logger logger = Logger.getLogger(UserMustChangePwd.class.getName());

   public ActionForward view(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         UserMustChangePwdImpl umcpImpl = new UserMustChangePwdImpl();
         umcpImpl.fillRequest(request, responseObj);
         this.fillProfileInfo(request, responseObj);
         request.setAttribute("RESPONSE", responseObj);
         return mapping.findForward("page");
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception :: " + var7.getMessage(), (Throwable)var7);
         return request.getUserPrincipal() != null ? mapping.findForward("home") : mapping.findForward("error");
      }
   }

   private void fillProfileInfo(HttpServletRequest request, JSONObject response) {
      JSONObject requestObject = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);

      try {
         Long policyId = response.optLong("POLICY_ID");
         Long loginId = response.optLong("LOGIN_ID");
         String userName = response.optString("LOGIN_NAME");
         String domainName = response.optString("DOMAIN_NAME");
         if (policyId > 0L) {
            String[] attribs = new String[]{"objectGUID", "distinguishedName"};
            Properties userProps = UserUtil.getUserObjectDetails(userName, domainName, attribs);
            Long layoutId = SULayoutHandler.getLayoutID(policyId);
            JSONObject layoutProps = new JSONObject();
            layoutProps.put("LAYOUT_ID", layoutId);
            layoutProps.put("ADMIN_VIEW", false);
            layoutProps.put("DOMAIN_NAME", domainName);
            layoutProps.put("LOGIN_ID", loginId);
            JSONObject layoutDetails = SULayoutHandler.getLayoutDetails(layoutProps, ResourceBundleMgr.getInstance().getBundle(requestObject));
            JSONObject json = layoutDetails.has("nonCustomFields") ? layoutDetails.getJSONObject("nonCustomFields") : new JSONObject();
            String jpegPhotoAttrib = Integer.toString(1957);
            boolean isJPEGPhoto = json.has(jpegPhotoAttrib);
            String photoAttrib = isJPEGPhoto && json.optString(jpegPhotoAttrib, null).equals("1") ? "jpegPhoto" : "thumbnailPhoto";
            if (userProps.containsKey(attribs[0]) && userProps.containsKey(attribs[1])) {
               JSONObject photoDetails = new JSONObject();
               SelfUpdateHandler.setPhotoPathInResponse(
                  requestObject, photoDetails, userProps.getProperty(attribs[0]), userProps.getProperty(attribs[1]), domainName, photoAttrib
               );
               Boolean photoExist = photoDetails.optBoolean("IS_PHOTO_EXISTS");
               response.put("PHOTO_EXIST", photoExist);
               if (photoExist) {
                  response.put("PHOTO_PATH", photoDetails.optString("PHOTO_PATH", null));
               }
            }
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }
   }

   public ActionForward changePassword(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         UserMustChangePwdImpl umcpImpl = new UserMustChangePwdImpl();
         umcpImpl.changePassword(request, response);
         return mapping.findForward(null);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception :: " + var6.getMessage(), (Throwable)var6);
         return request.getUserPrincipal() != null ? mapping.findForward("home") : mapping.findForward("error");
      }
   }
}
