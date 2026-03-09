package com.adventnet.tools.prevalent;

import javax.swing.JFrame;
import javax.swing.JOptionPane;

public final class Laterality {
   public static float licenseVersion = 2.0F;
   static String aboutMesg = "The AdventNet License Info Editor Version is 2.0";
   public static String[] productName = new String[]{
      "AdventNet SNMP Utilities",
      "AdventNet AgentToolkit - Java Edition",
      "AdventNet AgentToolkit - C Edition",
      "AdventNet Simulation Toolkit",
      "AdventNet Management Builder",
      "AdventNet WebNMS",
      "AdventNet QEngine",
      "AdventNet WebNMS MSP Edition",
      "AdventNet Fault Management Toolkit",
      "AdventNet Configuration Management Toolkit",
      "AdventNet Security Management API",
      "AdventNet SLM Toolkit",
      "AdventNet Mediation Server",
      "AdventNet Web Services Framework",
      "AdventNet Framework Services",
      "AdventNet Provisioning Framework",
      "AdventNet Bean Builder",
      "AdventNet ManageEngine JMX Studio",
      "AdventNet ManageEngine Applications Manager",
      "AdventNet WebNMS Studio",
      "AdventNet SNMP API",
      "AdventNet AgentTester",
      "AdventNet TL1 API",
      "AdventNet TMF Mediator",
      "AdventNet Console Builder",
      "AdventNet ManageEngine Applications Manager - WebSphere Edition"
   };
   public static int MAX_NO_OF_PRODUCTS = 26;
   static int SNMP_UTILITIES = 0;
   static int JAVA_AGENT_TOOLKIT = 1;
   static int C_AGENT_TOOLKIT = 2;
   static int SIMULATION_TOOLKIT = 3;
   static int MANAGEMENT_BUILDER = 4;
   static int WEB_NMS = 5;
   static int AUTOTEST_TOOLKIT = 6;
   static int WEB_NMS_MSP_EDITION = 7;
   static int FAULT_MANAGEMENT_TOOLKIT = 8;
   static int CONFIGURATION_MANAGEMENT_TOOLKIT = 9;
   static int SECURITY_MANAGEMENT_API = 10;
   static int SLM_TOOLKIT = 11;
   static int MEDIATION_SERVER = 12;
   static int WEB_SERVICES_FRAMEWORK = 13;
   static int FRAMEWORK_SERVICES = 14;
   static int PROVISIONING_FRAMEWORK = 15;
   static int BEAN_BUILDER = 16;
   static int MANAGE_ENGINE_JMX_STUDIO = 17;
   static int MANAGE_ENGINE_APPLICATIONS_MANAGER = 18;
   static int WEBNMS_STUDIO = 19;
   static int SNMP_API = 20;
   static int AGENT_TESTER = 21;
   static int TL1_API = 22;
   static int TMF_MEDIATOR = 23;
   static int CONSOLE_BUILDER = 24;
   static int MANAGE_ENGINE_APPLICATIONS_MANAGER_WEBSPHERE_EDITION = 25;

   private Laterality() {
   }

   public static int getMapValue(String product) {
      if (product == null) {
         return -1;
      } else {
         for (int i = 0; i < MAX_NO_OF_PRODUCTS; i++) {
            if (product.equals(productName[i])) {
               return i;
            }
         }

         return -1;
      }
   }

   public static int getHashCode(String s) {
      int h = 0;
      int off = 0;
      char[] val = s.toCharArray();
      int len = s.length();

      for (int i = 0; i < len; i++) {
         h = 31 * h + val[off++];
      }

      return h;
   }

   public static void showAboutDialog(JFrame frame) {
      JOptionPane.showMessageDialog(frame, aboutMesg, "About", 1);
   }
}
