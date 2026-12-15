import { Component, type SubmitEvent } from "react";
import { createRoot } from "react-dom/client";
import { api, ApiError, type User, type Role, type Appointment, type Vaccine } from "./server";
import "./style.css";

const initial = {
  user: null as User | null, role: "patient" as Role, register: false,
  vaccines: [] as Vaccine[], appointments: [] as Appointment[],
  date: "", names: null as string[] | null, busy: false, error: "", message: ""
};

class App extends Component<object, typeof initial> {
  state = initial;

  componentDidMount() {
    this.run(async () => {
      const user = await api<User | null>("session");
      if (user) await this.refresh(user);
    });
  }

  async run(action: () => Promise<void>) {
    this.setState({ busy: true, error: "", message: "" });
    try {
      await action();
    } catch (err) {
      if (err instanceof ApiError && err.status === 401 && this.state.user) this.setState(initial);
      this.setState({ error: err instanceof ApiError ? err.message : "Cannot reach the scheduler. Check the server." });
    } finally {
      this.setState({ busy: false });
    }
  }

  async refresh(user: User, message = "") {
    const [vaccines, appointments] = await Promise.all([
      api<Vaccine[]>("vaccines"), api<Appointment[]>("appointments")
    ]);
    this.setState({ user, vaccines, appointments, message });
  }

  signIn = (e: SubmitEvent<HTMLFormElement>) => {
    e.preventDefault();
    const { register, role } = this.state;
    const data = new FormData(e.currentTarget);
    this.run(async () => {
      const user = await api<User>(register ? "register" : "login",
        { role, username: data.get("username"), password: data.get("password") });
      await this.refresh(user);
    });
  };

  login() {
    const { register, busy, role } = this.state;
    return <main className="login">
      <section className="intro">
        <svg viewBox="0 0 300 210" aria-hidden="true">
          <ellipse cx="140" cy="184" rx="120" ry="12" fill="#accfbe"/>
          <g transform="rotate(-8 138 100)" stroke="#164d46" strokeWidth="4">
            <rect x="54" y="34" width="178" height="143" rx="17" fill="#164d46"/>
            <rect x="46" y="28" width="178" height="143" rx="17" fill="#fffdf3"/>
            <path d="M46 69V45Q46 28 63 28H207Q224 28 224 45V69Z" fill="#ef936e"/>
            {[86,181].map(x=><rect key={x} x={x} y="14" width="12" height="32" rx="6" fill="#fffdf3"/>)}
            {Array.from({length:12},(_,i)=><rect key={i} x={66+i%4*36} y={83+Math.floor(i/4)*26}
              width="22" height="16" rx="4" fill={i===5?"#ef936e":"#cbe1d6"} stroke="none"/>)}
          </g>
          <circle cx="216" cy="143" r="42" fill="#167964" stroke="#fffdf3" strokeWidth="5"/>
          <path d="M197 143l13 13 25-28" fill="none" stroke="white" strokeWidth="8" strokeLinecap="round" strokeLinejoin="round"/>
        </svg>
        <h1>{role === "patient" ? "Plan your next visit" : "Manage your schedule"}</h1>
        <p>{role === "patient" ? "Find a caregiver, book a vaccine and see your appointments in one place."
          : "Share available dates, update doses and see your patient appointments."}</p>
      </section>
      <form onSubmit={this.signIn}>
        <h2>{register ? "Create account" : "Sign in"}</h2>
        <div className="switch">{(["patient","caregiver"] as const).map(r =>
          <button type="button" key={r} aria-pressed={role===r} disabled={busy}
            onClick={()=>this.setState({role:r,error:""})}>{r}</button>)}</div>
        <label>Username<input name="username" autoComplete="username" required maxLength={255}/></label>
        <label>Password<input type="password" name="password" required
          autoComplete={register ? "new-password" : "current-password"}/></label>
        {register && <small>Use 8+ characters with uppercase, lowercase, a number and one of ! @ # ?. No spaces.</small>}
        {this.notice()}
        <button disabled={busy}>{register ? "Create account" : "Sign in"}</button>
        <button className="link" type="button" disabled={busy}
          onClick={()=>this.setState({register:!register,error:""})}>
          {register ? "Already registered? Sign in" : "Create an account"}</button>
      </form>
    </main>;
  }

  notice() {
    const {error,message} = this.state;
    return error ? <p role="alert">{error}</p> : message && <p role="status">{message}</p>;
  }

  dashboard(user: User) {
    const {busy,date,names,vaccines,appointments} = this.state;
    const patient = user.role === "patient";
    const save = (path: string, data: object, message: string) => this.run(async () => {
      await api(path, data);
      this.setState({names:null});
      await this.refresh(user, message);
    });
    return <main className="dashboard">
      <small>{user.role} dashboard</small>
      <div className="row"><h1>Welcome, {user.username}</h1>
        <button className="link" disabled={busy} onClick={()=>this.run(()=>this.refresh(user))}>Refresh</button>
      </div>
      {this.notice()}
      <div className="grid">
        <section>
          <h2>{patient ? "Book a vaccine" : "Add availability"}</h2>
          <form onSubmit={e=>{
            e.preventDefault();
            if (!patient) return save("availability",{date},"Availability added for "+date+".");
            this.run(async ()=>this.setState({names:await api<string[]>("availability?date="+date)}));
          }}>
            <label>Appointment date<input required type="date" value={date} disabled={busy}
              onChange={e=>this.setState({date:e.target.value,names:null,error:"",message:""})}/></label>
            <button disabled={busy}>{patient ? "Check availability" : "Add date"}</button>
          </form>
          {patient && names && (names.length ? <form onSubmit={e=>{
            e.preventDefault();
            save("appointments",{date,vaccine:new FormData(e.currentTarget).get("vaccine")},"Appointment booked.");
          }}>
            <p>Available caregivers: {names.join(", ")}. Assigned to {names[0]} if still available.</p>
            <label>Vaccine<select name="vaccine" required defaultValue="">
              <option value="">Choose a vaccine</option>
              {vaccines.filter(v=>v.doses>0).map(v=><option key={v.name}>{v.name}</option>)}
            </select></label>
            <button disabled={busy || !vaccines.some(v=>v.doses>0)}>Reserve appointment</button>
          </form> : <p>No caregivers available. Try another date.</p>)}
        </section>
        <section>
          <h2>Vaccine inventory</h2>
          {vaccines.length ? vaccines.map(v=><div className="row item" key={v.name}>
            <strong>{v.name}</strong><span>{v.doses} {v.doses===1?"dose":"doses"}</span></div>) : <p>No vaccines in stock.</p>}
          {!patient && <form onSubmit={e=>{
            e.preventDefault();
            const data = new FormData(e.currentTarget);
            save("vaccines",{name:data.get("name"),doses:Number(data.get("doses"))},"Inventory updated.");
          }}>
            <label>Vaccine name<input name="name" required/></label>
            <label>Doses to add<input type="number" min="1" max="2147483647" name="doses" required/></label>
            <button disabled={busy}>Add doses</button>
          </form>}
        </section>
      </div>
      <section>
        <h2>My appointments</h2>
        {appointments.length ? <table><thead><tr><th>ID</th><th>Date</th><th>Vaccine</th>
          <th>{patient?"Caregiver":"Patient"}</th></tr></thead>
          <tbody>{appointments.map(a=><tr key={a.id}><td>{a.id}</td><td>{a.date}</td>
            <td>{a.vaccine}</td><td>{a.contact}</td></tr>)}</tbody></table> : <p>No appointments yet.</p>}
      </section>
    </main>;
  }

  render() {
    const {user,busy} = this.state;
    return <>
      <header><div className="row"><strong><b>+</b> Vaccine Scheduler</strong>
        {user && <button className="link" disabled={busy} onClick={()=>this.run(async ()=>{
          await api("logout",{}); this.setState(initial);
        })}>Sign out</button>}</div></header>
      {user ? this.dashboard(user) : this.login()}
    </>;
  }
}

createRoot(document.getElementById("root")!).render(<App/>);
