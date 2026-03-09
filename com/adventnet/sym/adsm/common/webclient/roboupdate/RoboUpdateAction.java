package com.adventnet.sym.adsm.common.webclient.roboupdate;

import com.manageengine.ads.fw.roboupdate.RoboUpdateHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class RoboUpdateAction extends DispatchAction {
   private Logger logger = Logger.getLogger("ADSLogger");

   public ActionForward unspecified(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject schedulerSettings = RoboUpdateHandler.getSchedulerSettings();
         JSONObject calendarSettings = RoboUpdateHandler.getCalendarSettings();
         request.setAttribute("SCHEDULER_SETTINGS", schedulerSettings);
         request.setAttribute("CALENDAR_SETTINGS", calendarSettings);
         this.logger.log(Level.INFO, "Product settings fetched from XML and DB successfully");
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return actionmapping.findForward("RoboUpdateSettings");
   }

   public ActionForward checkClientProxy(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) {
      return actionmapping.findForward("ClientProxy");
   }
}
