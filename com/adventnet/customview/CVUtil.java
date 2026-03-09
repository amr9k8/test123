package com.adventnet.customview;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class CVUtil {
   public static final Logger OUT = Logger.getLogger("CVOUT");
   public static final Logger ERR = Logger.getLogger("CVERR");

   private CVUtil() {
   }

   public static DataObject getDOForCVName(String cvName) throws CustomViewException {
      if (cvName == null) {
         throw new CustomViewException("Custom View Name is NULL ");
      } else {
         DataObject doo = null;

         try {
            List listOfPers = new ArrayList();
            listOfPers.add("CustomViewConfiguration");
            listOfPers.add("SelectQuery");
            Criteria cvCondition = new Criteria(Column.getColumn("CustomViewConfiguration", "CVNAME"), cvName, 0);
            return ((Persistence)BeanUtil.lookup("Persistence")).get(listOfPers, listOfPers, cvCondition);
         } catch (Exception var5) {
            throw new CustomViewException(var5.getMessage(), var5);
         }
      }
   }
}
