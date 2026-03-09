package com.manageengine.ads.fw.common.compliance.reporter.table.model;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;

public class ManageComplianceTableDataHandler extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(ManageComplianceTableDataHandler.class.getName());

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
      selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "LAYOUT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "IS_SECURITY_POSTURE"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayout", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "POLICY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "DESCRIPTION"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "IS_PREDEFINED"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "IS_ENABLED"));
      boolean isExtensionFeatureEnabled = false;

      try {
         isExtensionFeatureEnabled = ObjectFactory.getInstance().getFeatureAdapter().isEnabled("EXTENSION");
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in checking extension feature", (Throwable)var7);
      }

      if (isExtensionFeatureEnabled) {
         selectQuery.addJoin(new Join("CompliancePolicy", "FwComplianceVsInstalledExtension", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
         selectQuery.addJoin(new Join("FwComplianceVsInstalledExtension", "FwInstalledExtensions", new String[]{"EXTENSION_UID"}, new String[]{"UID"}, 1));
         selectQuery.addSelectColumn(Column.getColumn("FwInstalledExtensions", "UID"));
         selectQuery.addSelectColumn(Column.getColumn("FwInstalledExtensions", "DISPLAY_NAME"));
      }

      selectQuery.addSortColumn(new SortColumn(Column.getColumn("CompliancePolicy", "IS_ENABLED"), false));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(selectQuery);
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      boolean isAdmin = false;

      try {
         isAdmin = UserHandler.isAdmin(requestHandler.getUserID());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in checking getting admin", (Throwable)var5);
      }

      return requestHandler.getUserID() != null && requestHandler.getUserID() != 0L && !isAdmin
         ? new Criteria(Column.getColumn("ADSLayout", "USER_ID"), requestHandler.getUserID(), 0)
         : super.getDefaultCriteria(requestHandler, tableRequestHandler);
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler elarequestHandler, ClientTableDBRequestHandler requestHandler) throws BaseStatusCode {
      return new SortColumn(Column.getColumn("ADSLayout", "PRIORITY_ID"), true);
   }

   @Override
   protected Column getKeyBasedSearchConditionColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) {
      return Column.getColumn("CompliancePolicy", "IS_PREDEFINED");
   }
}
