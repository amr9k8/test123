package com.manageengine.ads.fw.appspane;

import com.manageengine.ads.fw.dashboard.DashboardHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class AppsPanePromotion {
   private static volatile AppsPanePromotion instance = null;

   public static AppsPanePromotion getInstance() {
      if (instance == null) {
         synchronized (AppsPanePromotion.class) {
            if (instance == null) {
               instance = new AppsPanePromotion();
            }
         }
      }

      return instance;
   }

   public String getPromotionContainer(HttpServletRequest request, HttpServletResponse response) {
      String productName = request.getParameter("PRODUCT_NAME");
      String parentProductName = request.getParameter("PARENT_PRODUCT");
      Long parentProductId = CommonUtil.getParentProductId();
      boolean isFwDashboard = com.manageengine.ads.fw.common.util.CommonUtil.getProductParamValue(parentProductId, "FW_DASHBOARD") != null;
      JSONObject promotionComponent;
      if (isFwDashboard) {
         Long productId = com.manageengine.ads.fw.common.util.CommonUtil.getProductId(productName);
         JSONObject productDetails = DashboardHandler.getProductDetails(productId, true);
         promotionComponent = DashboardHandler.getPromotionalComponent(null, productDetails, true, productId, request);
      } else {
         long tabId = DashboardHandler.getTabId(productName);
         promotionComponent = DashboardHandler.getPromotionalComponent(tabId, DashboardHandler.getProductDetails(tabId), request);
      }

      request.setAttribute("PROMOTION_COMPONENT", promotionComponent);
      request.setAttribute("PRODUCT_NAME", productName);
      request.setAttribute("PARENT_PRODUCT", parentProductName);
      return "promotion";
   }
}
