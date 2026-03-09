package com.manageengine.ads.fw.common.table.model;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.constants.ADSUITableConstants;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.HashMap;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSUITableModelContainer {
   private static HashMap<String, ADSUITableModel> tableModelContainer = new HashMap<>();

   public static ADSUITableModel getModel(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode, JSONException, ClassNotFoundException, InstantiationException, IllegalAccessException {
      ADSUITableModel model = null;
      if (tableIdentifier != null) {
         model = tableModelContainer.get(tableIdentifier.getTableName());
         if (model == null) {
            JSONObject tableDetails = ClientTableStructureHandler.getTableProperties(tableIdentifier);
            String handlerClass = tableDetails.optString("DATA_HANDLER_CLASS", null);
            Class<?> dynmaicClass = new WhitelistedReflectionHandler()
               .forName(handlerClass, "", ADSUITableConstants.ADSUITableSecurityConstants.ALLOWED_DATA_HANDLER_INTERFACE);
            model = (ADSUITableModel)dynmaicClass.newInstance();
            if (model != null) {
               tableModelContainer.put(tableIdentifier.getTableName(), model);
            }
         }
      }

      return model;
   }
}
