package com.manageengine.ads.fw.common.export;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.export.adapter.ExportPasswordAdapter;

public class DefaultExportPasswordImpl implements ExportPasswordAdapter {
   @Override
   public String getPassword(long userId) throws Exception {
      Persistence persistence = DBHandler.getPersistenceObject();
      Criteria criteria = new Criteria(Column.getColumn("ADSExportPasswords", "USER_ID"), userId, 0);
      DataObject dataObject = persistence.get("ADSExportPasswords", criteria);
      if (!dataObject.isEmpty()) {
         Row row = dataObject.getRow("ADSExportPasswords");
         return (String)row.get("PASSWORD");
      } else {
         return null;
      }
   }

   @Override
   public void createOrUpdatePassword(long userId, String password) throws Exception {
      Persistence persistence = DBHandler.getPersistenceObject();
      Criteria criteria = new Criteria(Column.getColumn("ADSExportPasswords", "USER_ID"), userId, 0);
      DataObject dataObject = persistence.get("ADSExportPasswords", criteria);
      Row row = dataObject.getRow("ADSExportPasswords");
      if (row == null) {
         row = new Row("ADSExportPasswords");
         row.set("USER_ID", userId);
         row.set("PASSWORD", password);
         dataObject.addRow(row);
      } else {
         row.set("PASSWORD", password);
         dataObject.updateRow(row);
      }

      persistence.update(dataObject);
   }

   @Override
   public void deletePassword(long userId) throws Exception {
      Persistence persistence = DBHandler.getPersistenceObject();
      DeleteQueryImpl deleteQuery = new DeleteQueryImpl("ADSExportPasswords");
      deleteQuery.setCriteria(new Criteria(Column.getColumn("ADSExportPasswords", "USER_ID"), userId, 0));
      persistence.delete(deleteQuery);
   }
}
