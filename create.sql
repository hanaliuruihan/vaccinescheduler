-- added if not exists to each table decleration to initialize the database when it starts without throwing an error if the tables already exist
CREATE TABLE IF NOT EXISTS Caregivers (
    Username varchar(255),
    Salt BINARY(16),
    Hash BINARY(16),
    PRIMARY KEY (Username)
);

CREATE TABLE IF NOT EXISTS Patients (
    Username varchar(255),
    Salt BINARY(16),
    Hash BINARY(16),
    PRIMARY KEY (Username)
);

CREATE TABLE IF NOT EXISTS Availabilities (
    Time date,
    Username varchar(255) REFERENCES Caregivers,
    PRIMARY KEY (Time, Username)
);

CREATE TABLE IF NOT EXISTS Vaccines (
    Name varchar(255),
    Doses int,
    PRIMARY KEY (Name)
);

CREATE TABLE IF NOT EXISTS Appointment (
    PName varchar(255),
    CName varchar(255),
    VName varchar(255),
    Time date,
    ApptID INT,
    PRIMARY KEY (ApptID),
    FOREIGN KEY (Pname) REFERENCES Patients(Username),
    FOREIGN KEY (Vname) REFERENCES Vaccines(Name),
    FOREIGN KEY (CName) REFERENCES Caregivers(Username)
);
