package com.manageengine.ads.fw.common.layout;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public abstract class EmbedDashboardAdapter extends DefaultLayoutAdapterImpl {
   public void preProcess(HttpServletRequest request, JSONObject params) throws BaseStatusCode {
   }

   public void fillResponse(JSONObject result) throws BaseStatusCode {
   }

   public int getCreationLimit() {
      return 0;
   }

   public JSONObject checkEmbedDashboard(HttpServletRequest request, boolean isDashboard) throws BaseStatusCode {
      return new JSONObject();
   }

   public boolean isTokenRequired() {
      return true;
   }

   public JSONObject regenerateUrl(Row row, boolean isDashboard) throws BaseStatusCode {
      return null;
   }

   public void setResponse(HttpServletRequest request, HttpServletResponse response) throws BaseStatusCode {
   }

   public void postProcess(JSONObject params) throws BaseStatusCode {
   }

   public boolean checkForDomainFilter(JSONObject params) throws DataAccessException {
      return false;
   }

   public void setEmbedDetails(JSONObject params, boolean isDashboard) throws BaseStatusCode {
   }

   public void setParams(JSONObject params) throws BaseStatusCode {
   }
}
