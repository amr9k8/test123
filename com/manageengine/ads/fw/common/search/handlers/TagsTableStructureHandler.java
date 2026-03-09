package com.manageengine.ads.fw.common.search.handlers;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureProviderImpl;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TagsTableStructureHandler extends ClientTableStructureProviderImpl {
   private static final Logger LOGGER = Logger.getLogger(TagsTableStructureHandler.class.getName());

   @Override
   protected JSONArray getColumnDefinition(TableUniqueIdentifier tableIdentifier, DataObject dobj) throws JSONException, DataAccessException, BaseStatusCode {
      try {
         JSONArray columnDefinitionArray = new JSONArray();
         Iterator<?> rowIterator = dobj.getRows("ADSUIColumnConfigurations");

         while (rowIterator.hasNext()) {
            Row row = (Row)rowIterator.next();
            String columnName = (String)row.get("COLUMNNAME");
            JSONObject columnDefinitionObj = JSONUtil.rowToJSON(row);
            if ("TAG_ACTIONS".equalsIgnoreCase(columnName) && UserHandler.isReadOnlyUser()) {
               columnDefinitionObj.put("CLASS", "hidden");
            }

            columnDefinitionArray.put(columnDefinitionObj);
         }

         return columnDefinitionArray;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception at TagsTableStructureHandler while fetching column definition :{0}", (Throwable)var8);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }
}
