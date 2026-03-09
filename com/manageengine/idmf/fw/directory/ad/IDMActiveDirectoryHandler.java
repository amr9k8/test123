package com.manageengine.idmf.fw.directory.ad;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import java.util.logging.Logger;

public class IDMActiveDirectoryHandler {
   private static Logger logger = Logger.getLogger(IDMActiveDirectoryHandler.class.getName());

   public static Criteria getActiveUsersCriteria(Long domainId) {
      return getUsersCriteria(domainId, 0);
   }

   public static Criteria getUsersCriteria(Long domainId, int isDeleted) {
      Criteria usersCriteria = new Criteria(Column.getColumn("IdmpodADUserDetails", "DOMAIN_ID"), domainId, 0);
      return usersCriteria.and(new Criteria(Column.getColumn("IdmpodADUserDetails", "IS_DELETED"), isDeleted, 0));
   }
}
