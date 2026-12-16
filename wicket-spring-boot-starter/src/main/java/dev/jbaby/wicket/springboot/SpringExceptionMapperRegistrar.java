/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.jbaby.wicket.springboot;

import org.apache.wicket.Application;
import org.apache.wicket.DefaultExceptionMapper;
import org.apache.wicket.IApplicationListener;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.beans.factory.config.BeanPostProcessor;

/**
 * Makes every {@link WebApplication} bean answer exceptions with {@link SpringExceptionMapper}.
 * <p>
 * Wicket resets the exception mapper to its {@link DefaultExceptionMapper} just before
 * {@link WebApplication#init()}, so the mapper is set right after {@code init()}, and only if the
 * application is still on Wicket's default: an application that sets an exception mapper of its
 * own in {@code init()} keeps it.
 * </p>
 *
 * @author Daniel Bartl
 */
class SpringExceptionMapperRegistrar implements BeanPostProcessor {

	@Override
	public Object postProcessAfterInitialization(Object bean, String beanName) {
		if (bean instanceof WebApplication webApplication) {
			webApplication.getApplicationListeners().add(new IApplicationListener() {
				@Override
				public void onAfterInitialized(Application application) {
					if (application.getExceptionMapperProvider().get().getClass() == DefaultExceptionMapper.class) {
						application.setExceptionMapperProvider(SpringExceptionMapper::new);
					}
				}
			});
		}
		return bean;
	}
}
