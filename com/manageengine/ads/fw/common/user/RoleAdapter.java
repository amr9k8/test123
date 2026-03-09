package com.manageengine.ads.fw.common.user;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import org.json.JSONArray;

public interface RoleAdapter {
   JSONArray getDelegatedRoles(long var1) throws Exception;

   SelectQuery finalizeActionSelectQuery(SelectQuery var1);

   boolean canCopyThisRole(Long var1);

   boolean canDeleteThisRole(Long var1);

   boolean canEditThisRole(Long var1);

   JSONArray getAssociatedTechs(Long var1) throws DataAccessException;

   SelectQuery finalizeUserDelegationSelectQuery(SelectQuery var1);
}
