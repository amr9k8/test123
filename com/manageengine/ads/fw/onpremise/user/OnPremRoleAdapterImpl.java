package com.manageengine.ads.fw.onpremise.user;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.user.RoleAdapter;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Iterator;
import org.json.JSONArray;

public class OnPremRoleAdapterImpl implements RoleAdapter {
   @Override
   public JSONArray getDelegatedRoles(long userId) throws Exception {
      return ADSObjectBuilder.getInstance().getTechnicianHandlerImpl().getDelegatedRoles(userId);
   }

   @Override
   public SelectQuery finalizeActionSelectQuery(SelectQuery selectQuery) {
      return selectQuery;
   }

   @Override
   public boolean canCopyThisRole(Long roleId) {
      return true;
   }

   @Override
   public boolean canDeleteThisRole(Long roleId) {
      return true;
   }

   @Override
   public boolean canEditThisRole(Long roleId) {
      return true;
   }

   @Override
   public JSONArray getAssociatedTechs(Long roleId) throws DataAccessException {
      JSONArray associatedTechs = new JSONArray();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSTechnicianDelegatedRoles"));
      selectQuery.addJoin(new Join("ADSTechnicianDelegatedRoles", "AaaUser", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      selectQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSTechnicianDelegatedRoles", "ROLE_ID"), roleId, 0));
      DataObject dataObject1 = CommonUtil.getPersistence().get(selectQuery);
      Iterator<?> users = dataObject1.getRows("AaaLogin");

      while (users.hasNext()) {
         Row user = (Row)users.next();
         associatedTechs.put(user.get("NAME"));
      }

      return associatedTechs;
   }

   @Override
   public SelectQuery finalizeUserDelegationSelectQuery(SelectQuery selectQuery) {
      return selectQuery;
   }
}
