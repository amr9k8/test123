package com.zoho.waf.pii.detector.ml;

import com.zoho.waf.pii.PIIException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.pii.util.PIIUtil;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import opennlp.tools.namefind.NameFinderME;
import opennlp.tools.namefind.TokenNameFinderModel;
import opennlp.tools.util.Span;

public class NameFinderMLModel {
   private static final Logger LOGGER = Logger.getLogger(NameFinderMLModel.class.getName());
   private static final String ML_MODEL_DIR = File.separator + "mlModels" + File.separator;
   private static final String NER_FINER_DIR = File.separator + "nerfinder";
   private static NameFinderMLModel ml;
   private Map<String, TokenNameFinderModel> mlModel = new HashMap<>();

   protected NameFinderMLModel(boolean resourceFromStream) throws PIIException {
      for (PIIType model : new MLDetector().getPIITypes()) {
         try {
            String path = ML_MODEL_DIR + model.getPIITypeName() + ".bin";
            if (resourceFromStream) {
               if (NameFinderMLModel.class.getResource(NER_FINER_DIR + path) == null) {
                  throw new IOException("ML resouce not found: " + path);
               }

               this.setMLModel(model.getPIITypeName(), new TokenNameFinderModel(NameFinderMLModel.class.getResource(NER_FINER_DIR + path)));
            } else {
               this.setMLModel(model.getPIITypeName(), new TokenNameFinderModel(new File(System.getProperty("models.dir") + path)));
            }
         } catch (IOException var5) {
            LOGGER.log(Level.SEVERE, var5.getMessage());
            throw new PIIException(PIIException.PIIErrorCode.ML_MODEL_NOT_FOUND, var5);
         }
      }
   }

   public TokenNameFinderModel getMLModel(String modelName) {
      return this.mlModel.get(modelName);
   }

   public void setMLModel(String modelName, TokenNameFinderModel model) {
      this.mlModel.put(modelName, model);
   }

   public Span[] findPII(String data, String modelName) {
      String[] tokens = PIIUtil.tokenize(data);
      return new NameFinderME(this.getMLModel(modelName)).find(tokens);
   }

   public static NameFinderMLModel getInstance(boolean resourceFromStream) throws PIIException {
      if (ml == null) {
         ml = new NameFinderMLModel(resourceFromStream);
      }

      return ml;
   }
}
