package com.zoho.authentication;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.zoho.mickey.bean.BeanHelper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public class AAAAuth implements AuthInterface {
   @Override
   public Long getAccountID() {
      Credential cred = AuthUtil.getUserCredential();
      return cred == null ? -1L : cred.getAccountId();
   }

   @Override
   public String getLoginName() {
      Credential cred = AuthUtil.getUserCredential();
      return cred == null ? null : cred.getLoginName();
   }

   @Override
   public Long getUserID() {
      Credential cred = AuthUtil.getUserCredential();
      return cred == null ? -1L : cred.getUserId();
   }

   @Override
   public boolean isUserExists(String role) {
      Credential cred = AuthUtil.getUserCredential();
      return cred != null ? cred.getRoles().contains(role) : false;
   }

   @Override
   public List<Long> getAccountIDs(List<String> roles) throws Exception {
      List<Long> accountIds = new ArrayList<>();
      SelectQuery query = new SelectQueryImpl(new Table("AaaAccount"));
      Column column = new Column("AaaAccount", "ACCOUNT_ID");
      query.addSelectColumn(column);
      query.addJoin(new Join("AaaAccount", "AaaAuthorizedRole", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 2));
      query.addJoin(new Join("AaaAuthorizedRole", "AaaRole", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
      query.setCriteria(new Criteria(new Column("AaaRole", "NAME"), roles.toArray(new String[roles.size()]), 8));
      List<Column> groupBy = new ArrayList<>(Arrays.asList(column));
      query.setGroupByClause(new GroupByClause(groupBy, new Criteria(column.count(), roles.size(), 0)));
      DataObject dobj = BeanHelper.getPersistenceBean().get(query);
      Iterator<Long> itr = dobj.get("AaaAccount", "ACCOUNT_ID");

      while (itr.hasNext()) {
         accountIds.add(itr.next());
      }

      return accountIds;
   }

   @Override
   public Locale getLocale() {
      Credential cred = AuthUtil.getUserCredential();
      return cred != null ? cred.getUserLocale() : null;
   }

   @Override
   public boolean isUserAuthenticated() {
      return AuthUtil.getUserCredential() != null;
   }
}
