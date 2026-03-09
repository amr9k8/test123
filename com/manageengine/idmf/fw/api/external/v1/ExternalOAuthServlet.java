package com.manageengine.idmf.fw.api.external.v1;

import com.manageengine.ads.fw.common.security.ADSAsymmetricEnDecrypt;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class ExternalOAuthServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(ExternalOAuthServlet.class.getName());
   private static final String STATE = "state";

   protected void doGet(HttpServletRequest request, HttpServletResponse response) {
      try {
         ArrayList<String> params = new ArrayList<>();
         ADSAsymmetricEnDecrypt asymmetricEnDecrypt = ObjectFactory.getInstance().getAsymmetricAlgorithmAdapter();
         String decryptedState = asymmetricEnDecrypt.decrypt(IDMCommonUtil.getOAuthRedirectionPrivateKey(), request.getParameter("state"));
         String[] stateArray = decryptedState.replaceAll(" ", "+").split("\\+");
         response.sendRedirect(getRedirectionURL(request, params, stateArray));
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }
   }

   private static String getRedirectionURL(HttpServletRequest request, ArrayList<String> params, String[] stateArray) throws Exception {
      Enumeration<String> parameterNames = request.getParameterNames();

      while (parameterNames.hasMoreElements()) {
         String parameterName = parameterNames.nextElement();
         if (parameterName.equals("state")) {
            if (stateArray.length > 1) {
               params.add("state");
               params.add(stateArray[1]);
            }
         } else {
            params.add(parameterName);
            params.add(request.getParameter(parameterName));
         }
      }

      return HttpUtil.constructUrl(stateArray[0], params.toArray(new String[0]));
   }
}
