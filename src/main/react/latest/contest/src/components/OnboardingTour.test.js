import { act } from "react";
import { createRoot } from "react-dom/client";
import OnboardingTour from "./OnboardingTour";

global.IS_REACT_ACT_ENVIRONMENT = true;

const mockSearch = jest.fn();
jest.mock("../api", () => ({
  contestApi: {
    searchCompetitions: (...args) => mockSearch(...args),
  },
}));

function mount(overrides = {}) {
  const container = document.createElement("div");
  document.body.appendChild(container);
  const root = createRoot(container);
  const props = {
    open: true,
    role: "STUDENT",
    route: "competitions",
    navigate: jest.fn(),
    onClose: jest.fn(),
    onFinish: jest.fn(),
    ...overrides,
  };
  act(() => {
    root.render(<OnboardingTour {...props} />);
  });
  return {
    container,
    props,
    unmount: () => {
      act(() => root.unmount());
      container.remove();
    },
  };
}

function clickButton(container, label) {
  const button = Array.from(container.querySelectorAll("button"))
    .find((node) => node.textContent.trim() === label);
  if (!button) throw new Error(`Button not found: ${label}`);
  act(() => {
    button.dispatchEvent(new MouseEvent("click", { bubbles: true }));
  });
}

beforeEach(() => {
  mockSearch.mockReset();
  mockSearch.mockResolvedValue({ items: [] });
});

test("switches to the page of a navigation step automatically", () => {
  const { container, props, unmount } = mount({ route: "calendar" });
  try {
    clickButton(container, "Next");
    expect(props.navigate).toHaveBeenCalledWith("competitions");
  } finally {
    unmount();
  }
});

test("opens an unregistered sample competition for the registration steps", async () => {
  mockSearch.mockResolvedValue({
    items: [
      { id: "registered", registrationMode: "INDIVIDUAL", registeredByMe: true },
      { id: "42", registrationMode: "INDIVIDUAL" },
    ],
  });
  const { container, props, unmount } = mount();
  try {
    await act(async () => {});
    for (let i = 0; i < 6; i += 1) {
      clickButton(container, "Next");
    }
    expect(props.navigate).toHaveBeenCalledWith("competition", { id: "42" });
  } finally {
    unmount();
  }
});

test("keeps tracking a target that appears after the step opens", () => {
  jest.useFakeTimers();
  const { container, unmount } = mount();
  let target;
  try {
    clickButton(container, "Next");
    expect(container.querySelector(".tour-spotlight")).toBeNull();

    target = document.createElement("div");
    target.setAttribute("data-tour", "nav-competitions");
    target.getBoundingClientRect = () => ({
      top: 100, left: 20, width: 200, height: 40, bottom: 140, right: 220, x: 20, y: 100,
    });
    document.body.appendChild(target);

    act(() => {
      jest.advanceTimersByTime(300);
    });
    expect(container.querySelector(".tour-spotlight")).not.toBeNull();
  } finally {
    unmount();
    if (target) target.remove();
    jest.useRealTimers();
  }
});

test("supports keyboard navigation and escape", () => {
  const { container, props, unmount } = mount();
  try {
    act(() => {
      window.dispatchEvent(new KeyboardEvent("keydown", { key: "ArrowRight" }));
    });
    expect(container.textContent).toContain("2 / 13");

    act(() => {
      window.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape" }));
    });
    expect(props.onClose).toHaveBeenCalledTimes(1);
  } finally {
    unmount();
  }
});

test("finishes from the last step", () => {
  const { container, props, unmount } = mount();
  try {
    for (let i = 0; i < 12; i += 1) {
      clickButton(container, "Next");
    }
    expect(container.textContent).toContain("13 / 13");
    clickButton(container, "Finish");
    expect(props.onFinish).toHaveBeenCalledTimes(1);
  } finally {
    unmount();
  }
});