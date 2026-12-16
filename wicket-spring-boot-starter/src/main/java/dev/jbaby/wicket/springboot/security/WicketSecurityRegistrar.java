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
package dev.jbaby.wicket.springboot.security;

import org.apache.wicket.Application;
import org.apache.wicket.IApplicationListener;
import org.apache.wicket.protocol.http.ResourceIsolationRequestCycleListener;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.request.cycle.IRequestCycleListener;
import org.springframework.beans.factory.config.BeanPostProcessor;

/**
 * Installs the request cycle listeners that fit Wicket to Spring Security on every
 * {@link WebApplication} bean, right after its {@code init()}:
 * <ul>
 * <li>Wicket's {@link ResourceIsolationRequestCycleListener}, unless the application has installed
 * one itself, since Spring Security's CSRF check leaves Wicket's page listeners to it;</li>
 * <li>{@link SecurityExceptionHandoffListener}, which hands Spring Security's refusals back to it.</li>
 * </ul>
 *
 * @author Daniel Bartl
 */
class WicketSecurityRegistrar implements BeanPostProcessor {

	@Override
	public Object postProcessAfterInitialization(Object bean, String beanName) {
		if (bean instanceof WebApplication webApplication) {
			webApplication.getApplicationListeners().add(new IApplicationListener() {
				@Override
				public void onAfterInitialized(Application application) {
					if (!hasResourceIsolation(application)) {
						application.getRequestCycleListeners().add(new ResourceIsolationRequestCycleListener());
					}
					application.getRequestCycleListeners().add(new SecurityExceptionHandoffListener());
				}
			});
		}
		return bean;
	}

	private static boolean hasResourceIsolation(Application application) {
		for (IRequestCycleListener listener : application.getRequestCycleListeners()) {
			if (listener instanceof ResourceIsolationRequestCycleListener) {
				return true;
			}
		}
		return false;
	}
}
