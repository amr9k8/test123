package com.manageengine.ads.fw.dashboard;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.layout.ComponentDataProvider;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class QuickLinksDataProvider implements ComponentDataProvider {
   private static final Logger LOGGER = Logger.getLogger(QuickLinksDataProvider.class.getName());
   private boolean isDataAvailable = false;

   @Override
   public boolean isDataAvailable() {
      return this.isDataAvailable;
   }

   @Override
   public JSONObject getDataModel(HttpServletRequest request, JSONObject params) {
      JSONObject dataModel = new JSONObject();
      new JSONObject();

      try {
         Long containerId = params.getLong("containerId");
         JSONArray links = new JSONArray();
         Criteria c = new Criteria(Column.getColumn("ADSQuickLinks", "CONTAINER_ID"), containerId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSQuickLinks");
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         DataObject dO = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, c));
         Iterator it = dO.getRows("ADSQuickLinks");

         while (it.hasNext()) {
            JSONObject linkDetails = new JSONObject();
            Row graphRow = (Row)it.next();

            for (String col : graphRow.getColumns()) {
               if (!col.equalsIgnoreCase("URL")) {
                  linkDetails.put(col, graphRow.get(col));
               }
            }

            boolean isIntegrated = false;
            c = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), linkDetails.get("PRODUCT_ID"), 0);
            DataObject productDetailDO = CommonUtil.getPersistence().get("ADSProductDetails", c);
            if (!productDetailDO.isEmpty()) {
               Row productDetailRow = productDetailDO.getRow("ADSProductDetails");
               isIntegrated = (Boolean)productDetailRow.get("IS_INTEGRATED");
               if (isIntegrated) {
                  String protocol = (String)productDetailRow.get("PROTOCOL");
                  String host = (String)productDetailRow.get("HOST");
                  int port = (Integer)productDetailRow.get("PORT");
                  String context = (String)productDetailRow.get("CONTEXT");
                  StringBuilder productURL = CommonUtil.constructURL(protocol, host, port, context);
                  productURL.append((String)graphRow.get("URL"));
                  linkDetails.put("URL", productURL.toString());
               }

               Row productRow = dO.getRow("ADSProducts", new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productDetailRow.get("PRODUCT_ID"), 0));
               linkDetails.put("PRODUCT_NAME", (String)productRow.get("PRODUCT_NAME"));
               linkDetails.put("IS_INTEGRATED", isIntegrated);
            }

            links.put(linkDetails);
         }

         dataModel.put(Long.toString(containerId), links);
         if (links.length() != 0) {
            this.isDataAvailable = true;
         }

         dataModel.put("IS_EMBER", params.has("IS_EMBER") ? params.getBoolean("IS_EMBER") : false);
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception occured at QuickLinksDataProvider : ", (Throwable)var23);
      }

      return dataModel;
   }
}
