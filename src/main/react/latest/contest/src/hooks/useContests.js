import { useCallback, useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatError } from "../utils/formatError";

/** Loads and refreshes the competition list for the competition board. */
export default function useContests() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const refresh = useCallback(({ silent = false } = {}) => {
    if (!silent) setLoading(true);
    setError("");
    return contestApi.competitions()
      .then((data) => {
        setItems(data || []);
        return data || [];
      })
      .catch((err) => {
        setError(formatError(err, "Unable to load competitions."));
        return [];
      })
      .finally(() => {
        if (!silent) setLoading(false);
      });
  }, []);

  useEffect(() => {
    let cancelled = false;
    contestApi.competitions()
      .then((data) => {
        if (!cancelled) setItems(data || []);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "Unable to load competitions."));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return { items, loading, error, setError, refresh };
}