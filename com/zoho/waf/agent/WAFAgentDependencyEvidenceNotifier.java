package com.zoho.waf.agent;

import com.google.common.collect.ImmutableList;
import com.zoho.waf.agent.call.WAFAgentServerPostCall;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.dependencycheck.WAFAgentDependencyCollector;
import com.zoho.waf.util.JSONUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import java.io.File;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.owasp.dependencycheck.Engine;
import org.owasp.dependencycheck.Engine.Mode;
import org.owasp.dependencycheck.analyzer.FileNameAnalyzer;
import org.owasp.dependencycheck.analyzer.HintAnalyzer;
import org.owasp.dependencycheck.analyzer.JarAnalyzer;
import org.owasp.dependencycheck.analyzer.VersionFilterAnalyzer;
import org.owasp.dependencycheck.dependency.Dependency;
import org.owasp.dependencycheck.dependency.Evidence;
import org.owasp.dependencycheck.dependency.EvidenceType;
import org.owasp.dependencycheck.utils.Settings;

public class WAFAgentDependencyEvidenceNotifier extends WAFAgentServerPostCall {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentDependencyEvidenceNotifier.class.getName());
   private static final String TEMP_DIR_PATH = System.getProperty("java.io.tmpdir") + "/dependency_check_temp_dir";
   private static final Engine ENGINE;
   private static final FileNameAnalyzer FILE_NAME_ANALYZER;
   private static final JarAnalyzer JAR_ANALYZER;
   private static final HintAnalyzer HINT_ANALYZER;
   private static final VersionFilterAnalyzer VERSION_FILTER_ANALYZER;
   private static final String NAME = "Name";
   private static final String SOURCE = "Source";
   private static final String VALUE = "Value";
   private static final String CONFIDENCE = "Confidence";
   private static final String FILE_TYPE = "Type";
   private static final String SOFTWARE_IDENTIFIERS = "SoftwareIdentifiers";
   private static final String VENDOR_WEIGHTINGS = "VendorWeightings";
   private static final String PRODUCT_WEIGHTINGS = "ProductWeightings";
   private static final String VERSION = "Version";
   private static final String SHA_1 = "SHA1";
   private static final String FILE = "File";
   private static final List<String> EXCLUDE_EVIDENCE = ImmutableList.of("developer id", "developer email", "developer name");
   private static final String SERVICE = "service";
   private static final String IP = "ip";
   private static final String EVIDENCE = "evidence";
   private static final String SHADED = "shaded";
   private static final String POM = "pom.xml";
   private static WAFLocalCacheStore localCacheStore;
   private static Map<String, String> storedPackagesList = new ConcurrentHashMap<>();
   private static Map<String, Boolean> dependencyList;

   public WAFAgentDependencyEvidenceNotifier(WAFAgentProxy agent) {
      super(agent, "/waf/agent/appPackageIdentifierServlet");
   }

   public static void getPackageListfromLocalCacheStore(WAFLocalCacheStore wafLocalCacheStore) {
      localCacheStore = wafLocalCacheStore;
      Collection<DataFormat> storedPackages = null;

      try {
         storedPackages = localCacheStore.getEvidenceProcessedAppPackages();
         if (storedPackages != null) {
            for (DataFormat storedPackage : storedPackages) {
               storedPackagesList.put(storedPackage.getString("Name"), storedPackage.getString("SHA1"));
            }
         }
      } catch (GeneralException var4) {
         LOGGER.log(Level.SEVERE, "Failed to retrieve list of packages whose evidence already processed", (Throwable)var4);
      }
   }

   private JSONObject collectEvidence() {
      if (ENGINE == null) {
         return null;
      } else {
         JSONObject result = new JSONObject();

         for (Entry<String, Boolean> entry : dependencyList.entrySet()) {
            String dependencyJar = entry.getKey();
            String fileType = WAFAgentDependencyEvidenceNotifier.DEPENDENCY_TYPE.JAR.name();

            try {
               if (!entry.getValue()) {
                  Dependency dependency = new Dependency(new File(dependencyJar));
                  if (storedPackagesList.containsKey(dependencyJar) && storedPackagesList.get(dependencyJar).equals(dependency.getSha1sum())) {
                     WAFAgentDependencyCollector.updateDependencyList(dependencyJar);
                  } else {
                     FILE_NAME_ANALYZER.analyze(dependency, ENGINE);
                     JAR_ANALYZER.analyzeDependency(dependency, ENGINE);
                     HINT_ANALYZER.analyze(dependency, ENGINE);
                     VERSION_FILTER_ANALYZER.analyze(dependency, ENGINE);
                     String fileName = dependency.getFileName();

                     for (Dependency pomDependency : ENGINE.getDependencies()) {
                        String pomFileName = pomDependency.getFileName();
                        String pomFilePath = pomDependency.getFilePath();
                        if (pomFileName.contains("pom.xml")
                           && pomFilePath.contains("pom.xml")
                           && StringUtil.splitToList('/', pomFileName).get(0).equals(fileName)) {
                           if (pomDependency.getVersion().equals("shaded")) {
                              fileType = WAFAgentDependencyEvidenceNotifier.DEPENDENCY_TYPE.SHADED_JAR.name();
                           } else {
                              JSONObject evidenceJsonObject = this.constructJSONObjectFromEvidence(
                                 pomDependency, WAFAgentDependencyEvidenceNotifier.DEPENDENCY_TYPE.FILE.name()
                              );
                              if (!evidenceJsonObject.isEmpty()) {
                                 result.put(pomFilePath, evidenceJsonObject);
                              }
                           }
                        }

                        ENGINE.removeDependency(pomDependency);
                     }

                     if (!fileName.endsWith(".jar")) {
                        fileType = WAFAgentDependencyEvidenceNotifier.DEPENDENCY_TYPE.FILE.name();
                     }

                     if (fileName.contains("shaded")) {
                        fileType = WAFAgentDependencyEvidenceNotifier.DEPENDENCY_TYPE.SHADED_JAR.name();
                     }

                     JSONObject evidenceJsonObject = this.constructJSONObjectFromEvidence(dependency, fileType);
                     if (!evidenceJsonObject.isEmpty()) {
                        result.put(dependencyJar, evidenceJsonObject);
                     }
                  }
               }
            } catch (Exception var15) {
               LOGGER.log(Level.SEVERE, "Failed to collect evidence for " + dependencyJar, (Throwable)var15);
            }
         }

         return result;
      }
   }

   private JSONObject constructJSONObjectFromEvidence(Dependency dependency, String fileType) {
      JSONObject evidenceJsonObject = new JSONObject();

      for (EvidenceType evidenceType : EvidenceType.values()) {
         JSONArray jsonArray = new JSONArray();

         for (Evidence evidence : dependency.getEvidence(evidenceType)) {
            String evidenceName = evidence.getName();
            if (!EXCLUDE_EVIDENCE.contains(evidenceName)) {
               JSONObject jsonObject = new JSONObject();
               jsonObject.put("Name", evidenceName);
               jsonObject.put("Source", evidence.getSource());
               jsonObject.put("Value", evidence.getValue());
               jsonObject.put("Confidence", evidence.getConfidence());
               jsonArray.put(jsonObject);
            }
         }

         evidenceJsonObject.put(evidenceType.name(), jsonArray);
      }

      if (!evidenceJsonObject.isEmpty()) {
         evidenceJsonObject.put("Type", fileType);
         evidenceJsonObject.put("File", dependency.getFileName());
         evidenceJsonObject.put("SHA1", dependency.getSha1sum());
         evidenceJsonObject.put("VendorWeightings", dependency.getVendorWeightings());
         evidenceJsonObject.put("ProductWeightings", dependency.getProductWeightings());
         evidenceJsonObject.put("Name", dependency.getName());
         evidenceJsonObject.put("Version", dependency.getVersion());
         evidenceJsonObject.put("SoftwareIdentifiers", dependency.getSoftwareIdentifiers());
      }

      return evidenceJsonObject;
   }

   private void initBodyParams(JSONObject evidence) {
      this.addPortalIDToBodyParam();
      this.addBodyParam("service", this.getAgentProxy().getWAFApp().getName());
      this.addBodyParam("ip", this.getAgentProxy().getWAFAgent().getIp());
      this.addBodyParam("evidence", evidence.toString());
   }

   public void sendEvidence() {
      JSONObject result = this.collectEvidence();
      if (result != null && !result.isEmpty()) {
         this.initBodyParams(result);

         try {
            this.doCall();

            for (String dependencyJar : result.keySet()) {
               if (!dependencyJar.contains("pom.xml")) {
                  WAFAgentDependencyCollector.updateDependencyList(dependencyJar);
                  storedPackagesList.put(dependencyJar, result.getJSONObject(dependencyJar).getString("SHA1"));
               }
            }

            this.storeProcessedPackagesToLocal();
            LOGGER.log(Level.INFO, "WAF Agent dependency evidence notification completed");
         } catch (WAFAgentServerCallException var4) {
            LOGGER.log(Level.SEVERE, "WAF Agent dependency evidence notification failed", (Throwable)var4);
         }
      }
   }

   private void storeProcessedPackagesToLocal() {
      Iterator<Entry<String, String>> processedPackages = storedPackagesList.entrySet().iterator();
      JSONArray packagesArray = new JSONArray();

      while (processedPackages.hasNext()) {
         Entry<String, String> processedPackage = processedPackages.next();
         JSONObject packageInfoObject = new JSONObject();
         packageInfoObject.put("Name", processedPackage.getKey());
         packageInfoObject.put("SHA1", processedPackage.getValue());
         packagesArray.put(packageInfoObject);
      }

      localCacheStore.storeEvidenceProcessedAppPackages(JSONUtil.toDataFormat(packagesArray));
   }

   static {
      Settings settings = null;
      Engine engine = null;
      FileNameAnalyzer fileNameAnalyzer = null;
      JarAnalyzer jarAnalyzer = null;
      HintAnalyzer hintAnalyzer = null;
      VersionFilterAnalyzer versionFilterAnalyzer = null;

      try {
         settings = new Settings();
         settings.setString("temp.directory", TEMP_DIR_PATH);
         settings.setString("hints.file", "dependencycheck-base-hint.xml");
         engine = new Engine(Mode.EVIDENCE_COLLECTION, settings);
         fileNameAnalyzer = new FileNameAnalyzer();
         jarAnalyzer = new JarAnalyzer();
         jarAnalyzer.initialize(settings);
         jarAnalyzer.prepareFileTypeAnalyzer(engine);
         hintAnalyzer = new HintAnalyzer();
         hintAnalyzer.initialize(settings);
         hintAnalyzer.prepare(engine);
         versionFilterAnalyzer = new VersionFilterAnalyzer();
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while loading Properties for OWASP Dependency-check", (Throwable)var7);
      }

      ENGINE = engine;
      FILE_NAME_ANALYZER = fileNameAnalyzer;
      JAR_ANALYZER = jarAnalyzer;
      HINT_ANALYZER = hintAnalyzer;
      VERSION_FILTER_ANALYZER = versionFilterAnalyzer;
      dependencyList = WAFAgentDependencyCollector.getDependencyList();
   }

   private static enum DEPENDENCY_TYPE {
      JAR,
      SHADED_JAR,
      FILE;

      // $VF: synthetic method
      private static WAFAgentDependencyEvidenceNotifier.DEPENDENCY_TYPE[] $values() {
         return new WAFAgentDependencyEvidenceNotifier.DEPENDENCY_TYPE[]{JAR, SHADED_JAR, FILE};
      }
   }
}
