package com.joutio.bff.contract;

import org.mockito.Mockito;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Objects;

/**
 * Simule ce dont dépendent les contrôleurs de la tranche web : le contrat ne lit que leurs signatures, aucun service
 * n'est appelé. Chaque type de paramètre de constructeur sans bean reçoit un mock, sans liste à tenir à jour.
 */
class ControllerDependencyMocks implements BeanDefinitionRegistryPostProcessor {

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
        ListableBeanFactory beans = (ListableBeanFactory) registry;
        Arrays.stream(registry.getBeanDefinitionNames())
                .map(name -> registry.getBeanDefinition(name).getBeanClassName())
                .filter(Objects::nonNull)
                .map(name -> ClassUtils.resolveClassName(name, getClass().getClassLoader()))
                .filter(type -> type.isAnnotationPresent(RestController.class))
                .flatMap(type -> Arrays.stream(type.getConstructors()))
                .map(Constructor::getParameterTypes)
                .flatMap(Arrays::stream)
                .distinct()
                .filter(type -> beans.getBeanNamesForType(type, true, false).length == 0)
                .forEach(type -> registry.registerBeanDefinition("mock:" + type.getName(),
                        mockOf(type)));
    }

    private static <T> org.springframework.beans.factory.config.BeanDefinition mockOf(Class<T> type) {
        return BeanDefinitionBuilder.genericBeanDefinition(type, () -> Mockito.mock(type)).getBeanDefinition();
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        // Tout est fait à l'enregistrement.
    }
}
