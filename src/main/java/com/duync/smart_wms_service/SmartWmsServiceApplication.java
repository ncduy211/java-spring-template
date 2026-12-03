package com.duync.smart_wms_service;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.duync.smart_wms_service.common.constant.CommonConst;

@SpringBootApplication
@EnableConfigurationProperties
@EnableScheduling
public class SmartWmsServiceApplication {

	public static void main(String[] args) {
		// Ghim múi giờ cố định trong JVM để LocalDateTime.now(), Hibernate và JDBC dùng cùng 1 giờ
		TimeZone.setDefault(TimeZone.getTimeZone(CommonConst.TIMEZONE));
		SpringApplication.run(SmartWmsServiceApplication.class, args);
	}

}
