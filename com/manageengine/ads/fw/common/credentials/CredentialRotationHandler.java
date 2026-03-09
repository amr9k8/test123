package com.manageengine.ads.fw.common.credentials;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.credentials.handler.BaseCredentialHandler;
import com.manageengine.ads.fw.common.credentials.interfaces.CredentialExecutionInterface;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CredentialRotationHandler {
   Logger logger = Logger.getLogger(CredentialRotationHandler.class.getName());
   private Long jobId;

   public void rotateCredential(Long jobId) {
      this.jobId = jobId;
      this.onInit();
      this.onRun();
   }

   public void onInit() {
      try {
         CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
            .getImpl("CREDENTIAL_EXECUTION_IMPL");
         this.logger.log(Level.INFO, "Initializing product Credential Schedule :: " + this.jobId);
         credentialExecutionInterface.initProductCredentialSchedule(this.jobId);
      } catch (Exception var2) {
         this.logger.log(Level.SEVERE, "Exception occurred while initializing Credential Rotation Schedule : ", (Throwable)var2);
      }
   }

   public void onRun() {
      try {
         Persistence persistence = DBHandler.getPersistence();
         SelectQuery selectQuery = DBUtil.getJoinQuery("ADSAuthCredentials", "ADSAuthCredentialTypes", "AUTH_TYPE_ID", "AUTH_TYPE_ID", 2, null);
         selectQuery.addJoin(
            new Join("ADSAuthCredentials", "ADSCredentialsRotationProps", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 2)
         );
         List<Column> selectColumnList = new ArrayList<>();
         selectColumnList.add(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"));
         selectColumnList.add(Column.getColumn("ADSAuthCredentials", "AUTH_TYPE_ID"));
         selectColumnList.add(Column.getColumn("ADSAuthCredentials", "VALIDITY"));
         selectColumnList.add(Column.getColumn("ADSAuthCredentialTypes", "AUTH_TYPE_ID"));
         selectColumnList.add(Column.getColumn("ADSAuthCredentialTypes", "CONFIG_TABLE_NAME"));
         selectColumnList.add(Column.getColumn("ADSAuthCredentialTypes", "AUTH_TYPE_NAME"));
         selectColumnList.add(Column.getColumn("ADSCredentialsRotationProps", "MODULE_PROPS"));
         selectColumnList.add(Column.getColumn("ADSCredentialsRotationProps", "AUTH_CREDENTIAL_ID"));
         selectQuery.addSelectColumns(selectColumnList);
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "IS_CREDENTIAL_ROTATABLE"), true, 0));
         DataObject authCredentialsDO = persistence.get(selectQuery);
         if (!authCredentialsDO.isEmpty()) {
            Iterator<Row> credentialTypesIterator = authCredentialsDO.getRows("ADSAuthCredentialTypes");

            while (credentialTypesIterator.hasNext()) {
               Row credentialTypeRow = credentialTypesIterator.next();
               BaseCredentialHandler credentialHandler = CredentialHandler.getInstanceFromType((String)credentialTypeRow.get("AUTH_TYPE_NAME"));
               Iterator<Row> adsCredentialIterator = authCredentialsDO.getRows(
                  "ADSAuthCredentials", new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_TYPE_ID"), credentialTypeRow.get("AUTH_TYPE_ID"), 0)
               );

               while (adsCredentialIterator.hasNext()) {
                  Row adsCredentialRow = adsCredentialIterator.next();
                  Row credentialRotationPropRow = authCredentialsDO.getRow(
                     "ADSCredentialsRotationProps",
                     new Criteria(Column.getColumn("ADSCredentialsRotationProps", "AUTH_CREDENTIAL_ID"), adsCredentialRow.get("AUTH_CREDENTIAL_ID"), 0)
                  );
                  JSONObject credentialRotationProps = new JSONObject((String)credentialRotationPropRow.get("MODULE_PROPS"));
                  BaseCredential credential = CredentialHandler.getCredential((Long)adsCredentialRow.get("AUTH_CREDENTIAL_ID"));

                  try {
                     this.logger.log(Level.INFO, "Starting credential rotation for :: " + credential.getAuthCredentialId().toString());
                     if (!this.isValid((Long)adsCredentialRow.get("VALIDITY"), 0L)) {
                        credentialHandler.rotateCredential(credential, credentialRotationProps, credentialRotationProps.getString("MODULE_NAME"));
                     }

                     this.logger.log(Level.INFO, "Ending credential rotation for :: " + credential.getAuthCredentialId().toString());
                  } catch (Exception var14) {
                     this.logger
                        .log(
                           Level.SEVERE,
                           "Exception occurred while rotation operation for credential :: "
                              + credential.getAuthCredentialId().toString()
                              + " :: "
                              + var14.getMessage(),
                           (Throwable)var14
                        );
                  }
               }
            }
         }
      } catch (Exception var15) {
         this.logger.log(Level.SEVERE, "Exception occurred while running Credential Rotation Schedule :: " + var15.getMessage(), (Throwable)var15);
      }
   }

   private boolean isValid(Long tokenValidity, Long delay) {
      if (tokenValidity == null) {
         return true;
      } else if (tokenValidity == -1L) {
         return false;
      } else {
         Date expiryDate = new Date((tokenValidity - delay) * 1000L);
         Date currentDate = new Date();
         return !expiryDate.after(currentDate);
      }
   }
}
