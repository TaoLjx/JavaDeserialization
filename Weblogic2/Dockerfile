# Alternative: Build WebLogic 10.3.6.0 from Oracle installer
# Use this if the vulhub image is unavailable.
#
# 1. Download wls1036_generic.jar from Oracle (requires free OTN account):
#    https://www.oracle.com/middleware/technologies/weblogic-server-downloads.html
# 2. Place it in this directory
# 3. Run: docker build -t weblogic:10.3.6.0 .
# 4. Update docker-compose.yml to use image: weblogic:10.3.6.0

FROM centos:7

RUN yum install -y java-1.8.0-openjdk-devel unzip which && \
    yum clean all

ENV JAVA_HOME=/usr/lib/jvm/java-1.8.0-openjdk
ENV MW_HOME=/u01/app/oracle/middleware
ENV WL_HOME=${MW_HOME}/wlserver

# Create Oracle user and response files
RUN groupadd -r oracle && useradd -r -g oracle oracle && \
    mkdir -p ${MW_HOME} && \
    chown -R oracle:oracle /u01

COPY wls1036_generic.jar /tmp/
COPY oraInst.loc /tmp/
COPY responseFile /tmp/

RUN chown oracle:oracle /tmp/wls1036_generic.jar && \
    su - oracle -c "java -jar /tmp/wls1036_generic.jar -mode=silent -silent_xml=/tmp/responseFile" && \
    rm /tmp/wls1036_generic.jar

# Create a WebLogic domain
RUN su - oracle -c "${WL_HOME}/common/bin/wlst.sh -skipWLSModuleScanning <<EOF
readTemplate('${WL_HOME}/common/templates/wls/wls.jar')
cd('/Security/base_domain/User/weblogic')
cmo.setPassword('weblogic123')
cd('/Server/AdminServer')
cmo.setListenPort(7001)
writeDomain('${MW_HOME}/user_projects/domains/base_domain')
closeTemplate()
exit()
EOF"

EXPOSE 7001 5556

CMD ["/u01/app/oracle/middleware/user_projects/domains/base_domain/startWebLogic.sh"]
