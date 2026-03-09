package com.adventnet.model.tree;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;
import com.adventnet.customview.service.ServiceProvider;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.model.Model;
import com.adventnet.tree.query.TreeQuery;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TreeModelCoreServiceProvider implements ServiceProvider {
   Logger logger = Logger.getLogger(this.getClass().getName());
   private TreeModelManager treeModelManager = null;
   private ServiceProvider nextServiceProvider = null;
   private CustomViewManagerContext customViewManagerContext = null;

   public TreeModelCoreServiceProvider() throws Exception {
      this.treeModelManager = TreeModelManager.getInstance();
      this.logger.log(Level.FINER, "TreeModelCoreServiceProvider : treeModelManager : {0}", this.treeModelManager);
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
      this.treeModelManager = null;
      this.nextServiceProvider = null;
      this.customViewManagerContext = null;
   }

   @Override
   public ViewData process(CustomViewRequest customViewRequest) throws CustomViewException {
      this.logger.log(Level.FINER, "TreeModelCoreServiceProvider : Inside process : {0}", customViewRequest);
      Model model = null;

      try {
         SelectQuery selectQuery = customViewRequest.getSelectQuery();
         this.logger.log(Level.FINER, "TreeModelCoreServiceProvider : selectQuery : {0}", selectQuery);
         TreeQuery tq = (TreeQuery)selectQuery;
         tq.compile(tq.getTreeDefinition());
         model = this.treeModelManager.getModel(tq);
      } catch (Exception var5) {
         throw new CustomViewException("Exception retrieving tree model from TreeModelManager", var5);
      }

      this.logger.log(Level.FINER, "TreeModelCoreServiceProvider : model : {0}", model);
      ViewData viewData = new ViewData(customViewRequest.getCustomViewConfiguration(), model);
      this.logger.log(Level.FINER, "TreeModelCoreServiceProvider : viewData : {0}", viewData);
      return viewData;
   }
}
