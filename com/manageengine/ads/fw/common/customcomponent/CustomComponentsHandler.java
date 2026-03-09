package com.manageengine.ads.fw.common.customcomponent;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public class CustomComponentsHandler {
   private static HashMap<String, HashMap<String, String>> customComponents = new HashMap<>();
   private static Map<String, ComponentAdapter> componentAdapterMap = new HashMap<>();
   private static CustomComponentsHandler instance = null;

   public static CustomComponentsHandler getInstance() throws Exception {
      if (instance == null) {
         instance = new CustomComponentsHandler();
      }

      return instance;
   }

   public ComponentAdapter getComponentAdapter(String className) throws Exception {
      ComponentAdapter componentAdapter = null;
      if (componentAdapterMap.containsKey(className)) {
         componentAdapter = componentAdapterMap.get(className);
      } else {
         WhitelistedReflectionHandler whitelistedReflectionHandler = new WhitelistedReflectionHandler();
         Class classObj = whitelistedReflectionHandler.forName(className, "", ComponentAdapter.class.getName());
         componentAdapter = (ComponentAdapter)classObj.newInstance();
         componentAdapterMap.put(className, componentAdapter);
      }

      return componentAdapter;
   }

   public HashMap<String, String> getCustomComponents(String moduleName) throws Exception {
      if (customComponents.containsKey(moduleName)) {
         return customComponents.get(moduleName);
      } else {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSCustomComponentsMapping"));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         Criteria renderToJoinCriteria = new Criteria(
            Column.getColumn("ADSCustomComponentsMapping", "RENDER_TO_ID"), Column.getColumn("ADSCustomComponentsRenderTo", "ID"), 0
         );
         Join renderToJoin = new Join("ADSCustomComponentsMapping", "ADSCustomComponentsRenderTo", renderToJoinCriteria, 2);
         selectQuery.addJoin(renderToJoin);
         Criteria modulesJoinCriteria = new Criteria(
            Column.getColumn("ADSCustomComponentsRenderTo", "MODULE_ID"), Column.getColumn("ADSClientModules", "MODULE_ID"), 0
         );
         modulesJoinCriteria = modulesJoinCriteria.and(new Criteria(Column.getColumn("ADSClientModules", "MODULE_NAME"), moduleName, 0));
         Join moduleJoin = new Join("ADSCustomComponentsRenderTo", "ADSClientModules", modulesJoinCriteria, 2);
         selectQuery.addJoin(moduleJoin);
         Persistence persistence = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject();
         DataObject dataObject = persistence.get(selectQuery);
         Iterator<?> rows = dataObject.getRows("ADSCustomComponentsMapping");
         HashMap<String, String> components = new HashMap<>();

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            Row renderTo = dataObject.getRow(
               "ADSCustomComponentsRenderTo", new Criteria(Column.getColumn("ADSCustomComponentsRenderTo", "ID"), row.get("RENDER_TO_ID"), 0)
            );
            components.put((String)renderTo.get("RENDER_TO"), (String)row.get("COMPONENT_NAME"));
         }

         customComponents.put(moduleName, components);
         return components;
      }
   }
}
