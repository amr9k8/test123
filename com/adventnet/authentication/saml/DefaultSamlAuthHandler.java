package com.adventnet.authentication.saml;

import com.adventnet.authentication.saml.settings.SamlSettings;
import com.adventnet.authentication.saml.util.SamlUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.ReadOnlyPersistence;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;

public class DefaultSamlAuthHandler implements SamlAuthHandler {
   @Override
   public boolean isSamlEnabled(HttpServletRequest request) throws Exception {
      return SamlUtil.isSamlEnabled();
   }

   @Override
   public SamlSettings getSamlSettings(HttpServletRequest request) throws Exception {
      return SamlUtil.getSamlSettings();
   }

   @Override
   public Properties getSPSettings(HttpServletRequest request) throws Exception {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("SAMLSP"));
      sq.addSelectColumn(Column.getColumn("SAMLSP", "*"));
      DataObject dob = ((ReadOnlyPersistence)BeanUtil.lookup("PureCachedPersistence")).get(sq);
      if (dob.isEmpty()) {
         throw new Exception("SP settings are not present");
      } else {
         return SamlUtil.getSPSettings(dob);
      }
   }
}
