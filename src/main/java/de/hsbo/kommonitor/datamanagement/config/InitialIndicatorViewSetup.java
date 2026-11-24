package de.hsbo.kommonitor.datamanagement.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OgcPublications;

import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;

@Component
@org.springframework.context.annotation.Profile("!internal-maintenance")
public class InitialIndicatorViewSetup implements ApplicationListener<ContextRefreshedEvent>, Ordered {

	Logger logger = LoggerFactory.getLogger(InitialIndicatorViewSetup.class);

	boolean alreadySetup = false;

	@Autowired
	private IndicatorsManager indicatorsManager;
	
	@Value("${kommonitor.recreateAllViewsOnStartup:false}")
	private boolean isRecreateAllViewsOnStartup;

	@Override
	public void onApplicationEvent(ContextRefreshedEvent event) {

		if(isRecreateAllViewsOnStartup) {
			logger.info("Begin initial recreation of indicator views to ensure that modified view definition is applied.");

			try {
				OgcPublications.complete(() -> {
					indicatorsManager.recreateAllViews();
					return null;
				});
			} catch (Exception e) {
				e.printStackTrace();
				logger.info("Recreation of indicator views failed. Error message: " + e.getMessage());
			}

			logger.info("Initial recreation of indicator views finished.");
		}
		else {
			logger.info("Initial recreation of indicator views is skipped according to config parameter 'kommonitor.recreateAllViewsOnStartup'.");
		}
	}

	@Override
	public int getOrder() {
		// TODO Auto-generated method stub
		return 3;
	}

}
