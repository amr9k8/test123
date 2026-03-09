package com.manageengine.ads.fw.promotion;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.net.URLConnection;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.IOUtils;
import org.json.JSONObject;

public class PromotionAPI implements PromotionConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile PromotionAPI instance = null;

   private PromotionAPI() {
   }

   public static PromotionAPI getInstance() {
      if (instance == null) {
         synchronized (PromotionAPI.class) {
            if (instance == null) {
               instance = new PromotionAPI();
            }
         }
      }

      return instance;
   }

   public String getFooterPromotion(HttpServletRequest request, HttpServletResponse response) {
      Boolean isPromotionClosed = (Boolean)request.getSession().getAttribute("FOOTER_PROMOTION_CLOSED");
      JSONObject responseJSON = new JSONObject();
      if (isPromotionClosed == null || !isPromotionClosed) {
         Long userId = AuthUtil.getUserCredential().getUserId();
         JSONObject footerPromotion = PromotionHandler.getFooterPromotion(userId);

         try {
            if (footerPromotion != null && footerPromotion.has("IMAGE_URL")) {
               request.getSession().setAttribute("IMAGE_URL", footerPromotion.optString("IMAGE_URL", null));
               responseJSON = footerPromotion;
            }
         } catch (Exception var8) {
            var8.printStackTrace();
         }
      }

      CommonUtil.setResponseJSON(response, responseJSON.toString());
      return null;
   }

   public String updatePromotionViewStatus(HttpServletRequest request, HttpServletResponse response) {
      String promotionId = request.getParameter("promotionId");
      Long statusFlag = Long.parseLong(request.getParameter("statusFlag"));
      Long userId = AuthUtil.getUserCredential().getUserId();
      if (statusFlag == PromotionConstants.STATUS_REMIND) {
         request.getSession().setAttribute("FOOTER_PROMOTION_CLOSED", true);
      } else {
         if (statusFlag == PromotionConstants.STATUS_VIEWED) {
            PromotionHandler.updateFooterViewCount(promotionId);
         }

         request.getSession().setAttribute("FOOTER_PROMOTION_CLOSED", true);
         PromotionHandler.addPromotionAudit(userId, promotionId, statusFlag);
      }

      return null;
   }

   public String getPromotionImage(HttpServletRequest request, HttpServletResponse response) {
      try {
         String imageURL = (String)request.getSession().getAttribute("IMAGE_URL");

         try {
            String mimetype = URLConnection.guessContentTypeFromName(imageURL);
            response.setContentType(mimetype);
         } catch (Exception var5) {
            logger.log(Level.INFO, "Exception while identifying contentType of promotion image ", (Throwable)var5);
         }

         IOUtils.write(PromotionHandler.getPromotionImage(imageURL), response.getOutputStream());
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return null;
   }
}
