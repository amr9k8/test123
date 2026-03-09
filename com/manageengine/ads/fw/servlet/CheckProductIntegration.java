package com.manageengine.ads.fw.servlet;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.IntegrationUtil;
import com.manageengine.ads.startup.util.RegistryUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class CheckProductIntegration extends HttpServlet {
   private static Logger out = Logger.getLogger("ADSLogger");

   public void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException {
      try {
         String productSeqId = request.getParameter("PRODUCT_SEQ_ID");
         String productName = request.getParameter("PRODUCT_NAME");
         boolean isProductIntegrated = IntegrationUtil.isIntegratedProduct(productName, productSeqId);
         if (CommonUtil.isSameHost(request.getRemoteAddr()) && !CommonUtil.isProductIntegrated(productName)) {
            CheckProductIntegration.out.log(Level.INFO, "Product not integrated, since product is in localhost marking for integration alert");
            if (CommonUtil.isParentProduct()) {
               HashMap<String, String> columnDetails = new HashMap<>();
               String guid = (String)DBUtil.getColumnValue(
                  "ADSProductInfos",
                  "GUID",
                  new Criteria(Column.getColumn("ADSProductInfos", "PRODUCT_ID"), String.valueOf(CommonUtil.getProductId(productName)), 0)
               );
               String installLocation = RegistryUtil.getInstalledLocation(guid);
               if (installLocation != null && !installLocation.isEmpty()) {
                  String productDetailFile = installLocation.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
                  columnDetails.put("PORT", StartupUtil.getProductDetails("PORT", productDetailFile));
                  columnDetails.put("PROTOCOL", StartupUtil.getProductDetails("PROTOCOL", productDetailFile));
                  columnDetails.put("IS_AVAILABLE", "true");
                  DBUtil.updateColumns(
                     "ADSProductDiscovery",
                     new Criteria(Column.getColumn("ADSProductDiscovery", "PRODUCT_ID"), CommonUtil.getProductId(productName), 0),
                     columnDetails
                  );
               }
            }
         }

         response.setContentType("text/html");
         PrintWriter out = response.getWriter();
         out.println(isProductIntegrated);
         out.flush();
      } catch (Exception var10) {
         CheckProductIntegration.out.log(Level.INFO, " Exception in CheckProductIntegration:" + var10.getMessage());
      }
   }
}
