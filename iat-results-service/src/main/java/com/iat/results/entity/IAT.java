/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package com.iat.results.entity;

/**
 *
 * @author Michael Janda
 */

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Lob;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Basic;
import jakarta.persistence.Index;


@Entity
@Table(name = "tests", indexes = {
    @Index(name = "tests", columnList = "client_id, test_name")
})
public class IAT implements java.io.Serializable {
    private static final long serialVersionUID = 1;
    private Long id = -1L, clientId = -1L; 
    private Integer numAdministrations, testSizeKB, resultFormat, numElements;
    private String testName, aesCode, redirectOnComplete;
    private boolean alternate = false, alternated = false;
    private byte[] deploymentDescriptor;
    private String version;

    public IAT() {}
  
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name="TestID")
    public Long getId() {
        return this.id;
    }

    public void setId(Long val) {
        this.id = val;
    }

    @Basic
    @Column(name = "test_name")
    public String getTestName() {
        return this.testName;
    }

    public void setTestName(String val) {
        this.testName = val;
    }

    @Basic
    @Column(name = "client_id")
    public Long getClientId() {
        return this.clientId;
    }
    public void setClientId(Long val) {
        this.clientId = val;
    }

    @Basic
    @Column(name = "num_administrations")
    public Integer getNumAdministrations() {
        return this.numAdministrations;
    }

    public void setNumAdministrations(Integer val) {
        this.numAdministrations = val;
    }

    @Basic
    @Column(name = "test_size_kb")
    public Integer getTestSizeKB() {
        return this.testSizeKB;
    }

    public void setTestSizeKB(Integer val) {
        this.testSizeKB = val;
    }

    @Basic
    @Column(name = "alternate")
    public boolean isAlternate() {
        return this.alternate;
    }


    public void setAlternate(boolean val) {
        this.alternate = val;
    }

    @Basic
    @Column(name="version")
    public String getVersion() {
        return this.version;
    }
    public void setVersion(String val) {
        this.version = val;
    }
    
    @Basic
    @Column(name = "result_format")
    public Integer getResultFormat() {
        return this.resultFormat;
    }

    public void setResultFormat(Integer val) {
        this.resultFormat = val;
    }

    @Lob
    @Column(name = "aes_code")
    public String getAESCode() {
        return this.aesCode;
    }

    public void setAESCode(String val) {
        this.aesCode = val;
    }

    @Lob
    @Column(name = "deployment_descriptor")
    public byte[] getDeploymentDescriptor() {
        return this.deploymentDescriptor;
    }

    public void setDeploymentDescriptor(byte[] val) {
        this.deploymentDescriptor = val;
    }

    @Basic
    @Column(name = "alternated")
    public boolean getAlternated() {
        return this.alternated;
    }

    public void setAlternated(boolean val) {
        this.alternated = val;
    }
    
    @Basic
    @Column(name = "redirect_on_complete")
    public String getRedirectOnComplete() {
        return this.redirectOnComplete;
    }
    public void setRedirectOnComplete(String val) {
        this.redirectOnComplete = val;
    }
    
    @Basic
    @Column(name = "num_elems")
    public Integer getNumElements() {
        return this.numElements;
    }
    public void setNumElements(Integer val) {
        this.numElements = val;
    }
    
}
