import { render, screen } from "@testing-library/react";
import App from "./App";

beforeEach(() => {
  window.location.hash = "#/jobs";
  window.CareerApplicationStore = { load: () => [], addOrUpdateFromJob: () => [] };
  window.CareerDeadlineUtils = { daysUntil: () => 10 };
  global.fetch = jest.fn(async url => ({
    ok: true,
    json: async () => ({ success: true, data: String(url).includes("metadata") ? { count: 0 } : [] })
  }));
});

afterEach(() => jest.restoreAllMocks());

test("renders the React career workspace", async () => {
  render(<App />);
  expect(screen.getByText("AmiLingo")).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Find opportunities worth preparing for" })).toBeInTheDocument();
  expect(await screen.findByText("No matching opportunities yet")).toBeInTheDocument();
});
