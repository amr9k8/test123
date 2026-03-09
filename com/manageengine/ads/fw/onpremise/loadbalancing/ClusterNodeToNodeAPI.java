package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ClusterNodeToNodeAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static ClusterNodeToNodeAPI nodeToNodeAPI = new ClusterNodeToNodeAPI();

   private ClusterNodeToNodeAPI() {
   }

   public static synchronized ClusterNodeToNodeAPI getInstance() {
      return nodeToNodeAPI;
   }

   public void startClusterInSecondary(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject reqJSON = JSONUtil.convertRequestToJSON(request);
         this.checkAuthentication(request, response, reqJSON);
         CommonUtil.setResponseJSON(response, ClusterHandler.startClusterInSecondary(reqJSON));
      } catch (Exception var4) {
         logger.log(Level.INFO, "");
      }
   }

   private void checkAuthentication(HttpServletRequest request, HttpServletResponse response, JSONObject data) throws Exception {
      JSONObject jsonResp = new JSONObject();
      String username = data.optString("USERNAME");
      String password = data.optString("PASSWORD");
      JSONObject authStatus = ClusterUtil.authenticate(username, password);
      if (!"success".equals(authStatus.optString("STATUS"))) {
         jsonResp.put("Error", I18N.getInstance().getBundle().getString("ads.cluster.error.auth_error"));
         jsonResp.put("AUTH_STATUS", "failure");
         CommonUtil.setResponseJSON(response, jsonResp.toString());
         throw new Exception("Authentication error");
      }
   }
}
