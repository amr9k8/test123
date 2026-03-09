package com.adventnet.model.tree;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;
import com.adventnet.customview.service.ServiceProvider;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.tree.TreeManagerUtility;
import com.adventnet.tree.query.TreeQuery;
import com.adventnet.tree.query.TreeQueryUtil;
import java.util.logging.Logger;

public class TreeModelBaseServiceProvider implements ServiceProvider {
   private Persistence persistence = null;
   private Logger logger = Logger.getLogger(this.getClass().getName());
   private ServiceProvider nextServiceProvider = null;
   private CustomViewManagerContext customViewManagerContext = null;

   public TreeModelBaseServiceProvider() throws Exception {
      try {
         this.persistence = (Persistence)BeanUtil.lookup("Persistence");
      } catch (Exception var2) {
         throw new Exception("cannot lookup Persistence bean Persistence", var2);
      }
   }

   @Override
   public String getServiceName() {
      return "TREE";
   }

   @Override
   public void setCustomViewManagerContext(CustomViewManagerContext customViewManagerContext) {
      this.customViewManagerContext = customViewManagerContext;
   }

   @Override
   public void setNextServiceProvider(ServiceProvider sp) {
      this.nextServiceProvider = sp;
   }

   @Override
   public void cleanup() {
      this.nextServiceProvider = null;
      this.customViewManagerContext = null;
   }

   @Override
   public ViewData process(CustomViewRequest customViewRequest) throws CustomViewException {
      try {
         if (!(customViewRequest.getSelectQuery() instanceof TreeQuery)) {
            DataObject dObj = customViewRequest.getCustomViewConfiguration();
            TreeQuery[] tQueries = TreeQueryUtil.getTreeQueryFromDO(dObj);
            customViewRequest.setSelectQuery(tQueries[0]);
         }

         SelectQuery selectQuery = customViewRequest.getSelectQuery();
         TreeQuery tq = (TreeQuery)selectQuery;
         if (tq.getTreeDefinition() == null) {
            DataObject tdef = TreeManagerUtility.getTreeDefinition(tq.getTreeType());
            tq.setTreeDefinition(tdef);
         }

         return this.nextServiceProvider.process(customViewRequest);
      } catch (Exception var5) {
         throw new CustomViewException("Exception while setting tdef", var5);
      }
   }
}
